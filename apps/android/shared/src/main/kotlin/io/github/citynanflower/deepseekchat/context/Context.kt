package io.github.citynanflower.deepseekchat.context

import io.github.citynanflower.deepseekchat.chat.ContextRound
import io.github.citynanflower.deepseekchat.chat.buildSystemPrompt
import io.github.citynanflower.deepseekchat.chat.getContextRounds
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.chat.ToolMode
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.LocalUsage
import io.github.citynanflower.deepseekchat.local.bool
import kotlin.math.roundToInt
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.visibleMessages
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 上下文预算（对齐 Web 的 context 模块）：默认日常档，只裁掉最旧的整轮。
 */
enum class ContextBudgetId(val wire: String, val label: String, val desc: String) {
    Conservative("conservative", "保守", "32K tokens"),
    Daily("daily", "日常", "64K tokens"),
    Large("large", "大窗口", "128K tokens"),
    ExtraLarge("xlarge", "超大窗口", "256K tokens");

    companion object {
        fun from(value: String?): ContextBudgetId = entries.firstOrNull { it.wire == value } ?: Daily
    }
}

/** 预算「跟随模式」：极速 128K，专家/创作 256K（2026-11-28 整体上调一档）。 */
const val BUDGET_FOLLOW = "follow"
/** 自定义档：数值存 settings.contextBudgetCustomK（K tokens）。 */
const val BUDGET_CUSTOM = "custom"

fun budgetLimitsOverride(value: String?, kTokens: Int): ContextLimits? =
    if (value == BUDGET_CUSTOM) customLimits(kTokens) else null

fun customLimits(kTokens: Int): ContextLimits {
    val soft = (kTokens.coerceIn(16, 512)) * 1000
    return ContextLimits(
        softLimit = soft,
        compressHint = (soft * 3) / 4,
        dialogueBudget = soft / 2,
        outputReserve = 8_000,
        hardLimit = 1_048_576,
    )
}

fun budgetFollowsMode(value: String?): Boolean = value.isNullOrBlank() || value == BUDGET_FOLLOW

/** 把设置里的预算值解析成真正生效的档位；follow/空值按会话模式决定。 */
fun resolveContextBudget(value: String?, modeId: String?): ContextBudgetId = when {
    value == BUDGET_CUSTOM -> ContextBudgetId.Daily   // 仅用于文案/标签，真正限制走 customLimits
    budgetFollowsMode(value) -> when (ModeId.from(modeId)) {
        ModeId.Chat -> ContextBudgetId.Large          // 极速 128K
        ModeId.Expert, ModeId.Create -> ContextBudgetId.ExtraLarge // 专家/创作 256K
    }
    else -> ContextBudgetId.from(value)
}

data class ContextLimits(
    val softLimit: Int,
    val compressHint: Int,
    val dialogueBudget: Int,
    val outputReserve: Int,
    val hardLimit: Int,
)

fun limitsFor(id: ContextBudgetId): ContextLimits = when (id) {
    ContextBudgetId.Conservative -> ContextLimits(32_000, 24_000, 12_000, 8_000, 1_048_576)
    ContextBudgetId.Daily -> ContextLimits(64_000, 48_000, 24_000, 8_000, 1_048_576)
    ContextBudgetId.Large -> ContextLimits(128_000, 96_000, 64_000, 8_000, 1_048_576)
    ContextBudgetId.ExtraLarge -> ContextLimits(256_000, 192_000, 128_000, 8_000, 1_048_576)
}

const val IMAGE_TOKEN_ESTIMATE = 1024
/** 服务端硬窗口（flash / pro 均 1M）；超窗是 400，必须发送前本地预检。 */
const val HARD_CONTEXT_WINDOW = 1_048_576
private const val MESSAGE_OVERHEAD = 4
private const val READ_LINK_TOKEN_ESTIMATE = 1200
private const val REMINDER_OVERHEAD = 24

private val CJK = Regex("[\\u3040-\\u30ff\\u3400-\\u4dbf\\u4e00-\\u9fff\\uf900-\\ufaff\\uac00-\\ud7af]")

fun estimateTextTokens(text: String): Int {
    if (text.isEmpty()) return 0
    var cjk = 0
    var other = 0
    text.codePoints().forEach { code ->
        val char = String(Character.toChars(code))
        if (CJK.containsMatchIn(char)) cjk++ else other++
    }
    return kotlin.math.ceil(cjk * 0.6 + other * 0.3).toInt()
}

fun estimateMessageTokens(message: LocalMessage, includeImages: Boolean = true): Int {
    if (message.role == "user") {
        var total = MESSAGE_OVERHEAD + estimateTextTokens(message.content)
        message.files.forEach { file ->
            total += if (file.isImage) {
                if (includeImages) IMAGE_TOKEN_ESTIMATE else 0
            } else {
                maxOf(64, minOf(32_000, kotlin.math.ceil(file.size / 4.0).toInt()))
            }
        }
        return total
    }
    var total = MESSAGE_OVERHEAD
    message.blocks.forEach { block ->
        when (block.str("type")) {
            "text" -> total += estimateTextTokens(block.str("text").orEmpty())
            "server_tool_use" -> total += estimateTextTokens(block["input"].toString()) + 8
            "web_search_tool_result" -> {
                (block["content"] as? JsonArray).orEmpty().forEach { item ->
                    val obj = item as? JsonObject ?: return@forEach
                    if (obj.str("type") == "web_search_result") {
                        total += estimateTextTokens(
                            (obj.str("title") ?: "") + (obj.str("snippet") ?: "") + (obj.str("url") ?: "")
                        ) + 4
                    }
                }
            }
            "web_fetch_tool_result" -> {
                total += if (block.str("kind") == "read_link") READ_LINK_TOKEN_ESTIMATE else 8
            }
        }
    }
    message.latestReminder?.let { total += estimateTextTokens(it) + REMINDER_OVERHEAD }
    return total
}

data class ContextPlan(
    val rounds: List<ContextRound>,
    val totalRounds: Int,
    val includedRounds: Int,
    val droppedRounds: Int,
    val includedTokens: Int,
    val totalTokens: Int,
    val atTokenLimit: Boolean,
)

fun estimateRoundTokens(round: ContextRound, includeImages: Boolean): Int =
    estimateMessageTokens(round.user, includeImages) + estimateMessageTokens(round.reply, includeImages)

fun selectContextRounds(
    rounds: List<ContextRound>,
    dialogueBudget: Int,
    includeImages: Boolean,
): ContextPlan {
    val selected = ArrayList<ContextRound>()
    var included = 0
    var atTokenLimit = false
    for (index in rounds.indices.reversed()) {
        val round = rounds[index]
        val cost = estimateRoundTokens(round, includeImages)
        if (selected.isNotEmpty() && included + cost > dialogueBudget) {
            atTokenLimit = true
            break
        }
        selected.add(round)
        included += cost
    }
    selected.reverse()
    return ContextPlan(
        rounds = selected,
        totalRounds = rounds.size,
        includedRounds = selected.size,
        droppedRounds = rounds.size - selected.size,
        includedTokens = included,
        totalTokens = rounds.sumOf { estimateRoundTokens(it, includeImages) },
        atTokenLimit = atTokenLimit,
    )
}

fun dialogueBudgetFor(systemTokens: Int, limits: ContextLimits): Int =
    minOf(limits.dialogueBudget, maxOf(8_000, limits.softLimit - limits.outputReserve - systemTokens))

/**
 * 发送前预检：管理器关闭时按「system + 全量历史 + 本条新消息」估算输入 tokens。
 * 超过服务端硬窗口就直接提示用户，不静默截断、也不等服务端 400（§B6）。
 */
fun estimateRequestTokens(systemPrompt: String, messages: List<LocalMessage>): Int =
    estimateTextTokens(systemPrompt) + messages.sumOf { estimateMessageTokens(it) }

data class ContextUsage(
    val budgetId: ContextBudgetId,
    val limits: ContextLimits,
    val plan: ContextPlan,
    val systemTokens: Int,
    /** 服务端注入的工具定义估算（flash 的 read_url/web_search），用于解释首轮 input 偏高 */
    val toolTokens: Int,
    val memoryTokens: Int,
    val outputReserve: Int,
    val contentTokens: Int,
    val estimatedTotal: Int,
    val percent: Int,
    val shouldCompact: Boolean,
    val overSoftLimit: Boolean,
    val lastUsage: LocalUsage?,
    /** 占用数字是否来自服务端实测（上一轮 usage）；false 时是纯估算，UI 加 ≈ */
    val measured: Boolean,
    /** 当前分支所有回答的累计 token（不含预估，只统计服务端返回的 usage） */
    val cumulativeUsage: LocalUsage,
    /** 当前分支已完成回答的平均输出速度（含首字等待/思考/工具调用），未完成的不计 */
    val averageTokensPerSecond: Int?,
)

fun analyzeSessionContext(
    session: LocalSession,
    budgetId: ContextBudgetId,
    contextManagerEnabled: Boolean,
    /** 自定义档时传入真实 limits（其余档位传 null） */
    limitsOverride: ContextLimits? = null,
): ContextUsage {
    val baseLimits = limitsOverride ?: limitsFor(budgetId)
    // E1：输出预留跟随模式的 max_tokens（创作 64K）；小预算档按一半软上限封顶，避免挤掉对话预算
    val limits = if (ModeId.from(session.modeId) == ModeId.Create) {
        baseLimits.copy(outputReserve = minOf(65_536, baseLimits.softLimit / 2))
    } else {
        baseLimits
    }
    val visible = session.visibleMessages()
    val profile = resolveSessionProfile(session.modeId, session.createModel)
    val includeImages = modelSupportsVision(profile.model)
    val system = buildSystemPrompt(session, includeMemory = contextManagerEnabled)
    val systemTokens = estimateTextTokens(system)
    val rounds = getContextRounds(visible)
    val plan = if (contextManagerEnabled) {
        selectContextRounds(
            rounds = rounds,
            dialogueBudget = dialogueBudgetFor(systemTokens, limits),
            includeImages = includeImages,
        )
    } else {
        ContextPlan(
            rounds = rounds,
            totalRounds = rounds.size,
            includedRounds = rounds.size,
            droppedRounds = 0,
            includedTokens = rounds.sumOf { estimateRoundTokens(it, includeImages) },
            totalTokens = rounds.sumOf { estimateRoundTokens(it, includeImages) },
            atTokenLimit = false,
        )
    }
    val memoryTokens = if (contextManagerEnabled) estimateTextTokens(session.memory.orEmpty()) else 0
    // 服务端会根据 tools 名称注入完整定义（约 1K tokens），本地估算单独归类，避免被当成「对话」膨胀
    val toolTokens = if (contextManagerEnabled && profile.tools != ToolMode.None) 1_000 else 0
    val outputReserve = limits.outputReserve
    // usage 优先（§24.9）：上一轮服务端实测总输入 + 其后新增消息的估算（未发送部分）。
    // 首条消息 / 导入会话 / 管理器关闭时才退回全量估算。
    val lastUsageIndex = visible.indexOfLast { it.role == "assistant" && it.usage != null }
    val lastUsage = visible.getOrNull(lastUsageIndex)?.usage
    val measuredInput = lastUsage?.let {
        it.inputTokens + it.cacheCreationInputTokens + it.cacheReadInputTokens
    }
    val pendingTokens = if (lastUsageIndex >= 0) {
        visible.drop(lastUsageIndex + 1).sumOf { estimateMessageTokens(it, includeImages) }
    } else {
        0
    }
    val measured = contextManagerEnabled && measuredInput != null
    val contentTokens = if (measured) {
        measuredInput!! + pendingTokens
    } else {
        systemTokens + toolTokens + plan.includedTokens
    }
    val estimatedTotal = contentTokens + outputReserve
    val cumulativeUsage = visible.fold(LocalUsage()) { acc, message ->
        val u = message.usage ?: return@fold acc
        LocalUsage(
            inputTokens = acc.inputTokens + u.inputTokens,
            cacheCreationInputTokens = acc.cacheCreationInputTokens + u.cacheCreationInputTokens,
            cacheReadInputTokens = acc.cacheReadInputTokens + u.cacheReadInputTokens,
            outputTokens = acc.outputTokens + u.outputTokens,
            webSearchRequests = acc.webSearchRequests + u.webSearchRequests,
        )
    }
    // 只统计已结束的回答：流式中不更新，数字在每轮结束后才变化。
    var timedOutput = 0
    var timedMillis = 0L
    visible.forEach { message ->
        if (message.role != "assistant" || message.status == "streaming") return@forEach
        val usage = message.usage ?: return@forEach
        val started = message.startedAt ?: return@forEach
        val finished = message.finishedAt ?: return@forEach
        if (finished <= started) return@forEach
        timedOutput += usage.outputTokens
        timedMillis += finished - started
    }
    val averageTokensPerSecond = if (timedMillis > 0) {
        (timedOutput * 1000.0 / timedMillis).roundToInt()
    } else {
        null
    }
    return ContextUsage(
        budgetId = budgetId,
        limits = limits,
        plan = plan,
        systemTokens = systemTokens,
        toolTokens = toolTokens,
        memoryTokens = memoryTokens,
        outputReserve = outputReserve,
        contentTokens = contentTokens,
        estimatedTotal = estimatedTotal,
        percent = minOf(
            100,
            ((contentTokens * 100.0) / (limits.softLimit - limits.outputReserve)).toInt()
        ),
        shouldCompact = contextManagerEnabled && estimatedTotal >= limits.compressHint,
        overSoftLimit = contextManagerEnabled && estimatedTotal > limits.softLimit,
        lastUsage = lastUsage,
        measured = measured,
        cumulativeUsage = cumulativeUsage,
        averageTokensPerSecond = averageTokensPerSecond,
    )
}

// ---------------------------------------------------------------------------
// 记忆整理冷却（5 分钟 / 至少 8 轮；自动与手动共用，§25.3）
// ---------------------------------------------------------------------------

const val MEMORY_COOLDOWN_MS = 5 * 60_000L
const val MEMORY_ROUND_GAP = 8

data class MemoryCooldownState(
    val remainingMs: Long,
    val remainingRounds: Int,
) {
    val blocked: Boolean get() = remainingMs > 0 || remainingRounds > 0
}

fun memoryCooldownState(session: LocalSession, now: Long = System.currentTimeMillis()): MemoryCooldownState {
    val at = session.memoryUpdatedAt ?: return MemoryCooldownState(0, 0)
    val rounds = getContextRounds(session.visibleMessages()).size
    return MemoryCooldownState(
        remainingMs = (at + MEMORY_COOLDOWN_MS - now).coerceAtLeast(0),
        remainingRounds = (session.memoryUpdatedRounds + MEMORY_ROUND_GAP - rounds).coerceAtLeast(0),
    )
}

// ---------------------------------------------------------------------------
// 摘要（prompt 与 transcript 构造；请求由 ViewModel 发）
// ---------------------------------------------------------------------------

const val SUMMARY_SYSTEM = """你是对话摘要助手。请把用户提供的对话记录压缩成一段可长期使用的记忆，供后续对话继续使用。
要求：
1. 保留用户身份/偏好/长期目标、已确认的事实与决定、关键结论、未完成事项与约定；
2. 不要编造、不要评价、不要输出 Markdown 标题或列表符号之外的格式；
3. 用第三人称陈述，中文，控制在 800 字以内；
4. 若同时提供了「此前记忆」，请把新信息与旧记忆合并去重，输出更新后的完整记忆。"""

const val SUMMARY_MAX_TOKENS = 2048
private const val TRANSCRIPT_TOKEN_BUDGET = 40_000

fun buildSummaryPrompt(messages: List<LocalMessage>, previousMemory: String?): String? {
    val entries = messages.mapNotNull { message ->
        if (message.role == "user") {
            val files = message.files.map { it.name }.filter { it.isNotBlank() }
            val content = message.content.trim()
            val attachment = if (files.isNotEmpty()) "［附件：${files.joinToString("、")}］" else ""
            "用户：$content${if (content.isNotBlank() && attachment.isNotBlank()) "\n" else ""}$attachment"
        } else {
            val text = getReplyText(message.blocks).trim()
            if (text.isBlank()) "" else "助手：$text"
        }
    }.filter { it.isNotBlank() }
    if (entries.isEmpty()) return null
    val selected = ArrayList<String>()
    var tokens = 0
    for (index in entries.indices.reversed()) {
        val entry = entries[index]
        val cost = estimateTextTokens(entry)
        if (selected.isNotEmpty() && tokens + cost > TRANSCRIPT_TOKEN_BUDGET) {
            selected.add("（更早的对话已省略，请结合此前记忆理解）")
            break
        }
        selected.add(entry)
        tokens += cost
    }
    val transcript = selected.reversed().joinToString("\n\n")
    return listOf(
        previousMemory?.trim()?.takeIf { it.isNotEmpty() }?.let { "此前记忆：\n$it" }.orEmpty(),
        "对话记录：\n$transcript",
    ).filter { it.isNotBlank() }.joinToString("\n\n")
}
