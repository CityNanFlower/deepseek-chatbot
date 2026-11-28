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
        attachmentsBudget = 16_000,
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
    /** 附件（图片/文档）单独预算：不挤占对话文本预算，图片轮次不被文本轮次挤掉 */
    val attachmentsBudget: Int,
    val hardLimit: Int,
)

fun limitsFor(id: ContextBudgetId): ContextLimits = when (id) {
    ContextBudgetId.Conservative -> ContextLimits(32_000, 24_000, 12_000, 8_000, 16_000, 1_048_576)
    ContextBudgetId.Daily -> ContextLimits(64_000, 48_000, 24_000, 8_000, 16_000, 1_048_576)
    ContextBudgetId.Large -> ContextLimits(128_000, 96_000, 64_000, 8_000, 32_000, 1_048_576)
    ContextBudgetId.ExtraLarge -> ContextLimits(256_000, 192_000, 128_000, 8_000, 32_000, 1_048_576)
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

/** 用户消息正文（含 latest_reminder 与消息头开销） */
fun estimateUserTextTokens(message: LocalMessage): Int =
    MESSAGE_OVERHEAD + estimateTextTokens(message.content) +
        (message.latestReminder?.let { estimateTextTokens(it) + REMINDER_OVERHEAD } ?: 0)

/** 附件：图片按视觉 token 估，文档按解析文本长度粗略估 */
fun estimateAttachmentTokens(message: LocalMessage, includeImages: Boolean = true): Int =
    message.files.sumOf { file ->
        if (file.isImage) {
            if (includeImages) IMAGE_TOKEN_ESTIMATE else 0
        } else {
            maxOf(64, minOf(32_000, kotlin.math.ceil(file.size / 4.0).toInt()))
        }
    }

/** 助手消息正文（历史 thinking 不随请求回传，故不计） */
fun estimateAssistantTextTokens(message: LocalMessage): Int =
    MESSAGE_OVERHEAD + message.blocks
        .filter { it.str("type") == "text" }
        .sumOf { estimateTextTokens(it.str("text").orEmpty()) }

/** 工具调用与工具结果（搜索/读网页，回传时重新计入 input） */
fun estimateToolResultTokens(message: LocalMessage): Int {
    var total = 0
    message.blocks.forEach { block ->
        when (block.str("type")) {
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
    return total
}

fun estimateMessageTokens(message: LocalMessage, includeImages: Boolean = true): Int {
    if (message.role == "user") {
        return estimateUserTextTokens(message) + estimateAttachmentTokens(message, includeImages)
    }
    return estimateAssistantTextTokens(message) +
        estimateToolResultTokens(message) +
        (message.latestReminder?.let { estimateTextTokens(it) + REMINDER_OVERHEAD } ?: 0)
}

/** 轮次 token 拆分：第一项 = 文本/工具结果（对话预算管），第二项 = 附件（附件预算管）。 */
fun estimateRoundSplitTokens(round: ContextRound, includeImages: Boolean): Pair<Int, Int> {
    val userText = estimateUserTextTokens(round.user)
    val attachments = if (includeImages) estimateAttachmentTokens(round.user) else 0
    val reply = estimateAssistantTextTokens(round.reply) +
        estimateToolResultTokens(round.reply) +
        (round.reply.latestReminder?.let { estimateTextTokens(it) + REMINDER_OVERHEAD } ?: 0)
    return (userText + reply) to attachments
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

/**
 * 上下文构成拆分（对齐 DSH「当前上下文」分类，按本产品实际发送内容归类）：
 * 系统提示词 / 长期记忆 / 工具定义 / 用户消息 / 附件 / 助手消息 / 工具结果 / 输出预留。
 * 有服务端 usage 时按估算比例缩放到实测总量（总数准、分类比例来自估算）。
 */
data class ContextBreakdown(
    val systemPrompt: Int,
    val memory: Int,
    val tools: Int,
    val userMessages: Int,
    val attachments: Int,
    val assistantMessages: Int,
    val toolResults: Int,
    val outputReserve: Int,
) {
    val contentTotal: Int
        get() = systemPrompt + memory + tools + userMessages + attachments + assistantMessages + toolResults

    /** 按比例缩放内容项（输出预留是固定额度，不参与缩放）。 */
    fun scaled(factor: Double): ContextBreakdown {
        if (factor <= 0 || factor == 1.0) return this
        fun s(v: Int): Int = kotlin.math.round(v * factor).toInt()
        return ContextBreakdown(
            systemPrompt = s(systemPrompt),
            memory = s(memory),
            tools = s(tools),
            userMessages = s(userMessages),
            attachments = s(attachments),
            assistantMessages = s(assistantMessages),
            toolResults = s(toolResults),
            outputReserve = outputReserve,
        )
    }
}

fun estimateRoundTokens(round: ContextRound, includeImages: Boolean): Int =
    estimateMessageTokens(round.user, includeImages) + estimateMessageTokens(round.reply, includeImages)

fun selectContextRounds(
    rounds: List<ContextRound>,
    dialogueBudget: Int,
    includeImages: Boolean,
    attachmentsBudget: Int = Int.MAX_VALUE,
): ContextPlan {
    val selected = ArrayList<ContextRound>()
    var included = 0
    var includedAttachments = 0
    var atTokenLimit = false
    for (index in rounds.indices.reversed()) {
        val round = rounds[index]
        val (textCost, attachmentCost) = estimateRoundSplitTokens(round, includeImages)
        // 双预算：文本/工具结果吃对话预算，图片/文档吃附件预算——
        // 图片不再挤占对话轮次（此前带图+联网会话 3-4 轮就裁到只剩最近几轮）
        val textFull = selected.isNotEmpty() && included + textCost > dialogueBudget
        val attachmentsFull = selected.isNotEmpty() && includedAttachments + attachmentCost > attachmentsBudget
        if (textFull || attachmentsFull) {
            atTokenLimit = true
            break
        }
        selected.add(round)
        included += textCost
        includedAttachments += attachmentCost
    }
    selected.reverse()
    return ContextPlan(
        rounds = selected,
        totalRounds = rounds.size,
        includedRounds = selected.size,
        droppedRounds = rounds.size - selected.size,
        includedTokens = included + includedAttachments,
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
    /** 当前分支已完成回答的平均输出速度（首个输出增量→流结束的纯生成耗时，扣除工具往返等待），未完成的不计 */
    val averageTokensPerSecond: Int?,
    /** 上下文构成分类（UI 彩条 + 图例） */
    val breakdown: ContextBreakdown,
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
            attachmentsBudget = limits.attachmentsBudget,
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
    // 锚点只信 done 轮：stopped 轮（打断）的 usage 是服务端取消时返回的残缺值
    // （真机实测 1.7K vs 当轮真实 20K+），信它会让占用骤降到 1%
    val lastUsageIndex = visible.indexOfLast { it.role == "assistant" && it.usage != null && it.status == "done" }
    val lastUsage = visible.getOrNull(lastUsageIndex)?.usage
    val measuredInput = lastUsage?.let {
        it.inputTokens + it.cacheCreationInputTokens + it.cacheReadInputTokens
    }
    // usage 优先（§24.9）：最后一条「有服务端 usage」的回答，其 input 只覆盖到它的提问为止；
    // 它自己的输出（正文 + 工具结果）会作为历史回传给下一次请求，必须一起计入当前上下文。
    // 之前漏了这一段：切到「新回答 / 被打断的回答」时，会少算上一条长回答的整段正文，
    // 表现为占比突然掉到很小（用户反馈：a 组回答很长，切到 b 分支却只占 1%）。
    val pendingTokens = if (lastUsageIndex >= 0) {
        val anchored = visible[lastUsageIndex]
        estimateMessageTokens(anchored, includeImages) +
            visible.drop(lastUsageIndex + 1).sumOf { estimateMessageTokens(it, includeImages) }
    } else {
        0
    }
    // 服务端实测只有在「这一轮与当前分支的发送集合一致」时才有意义：
    // 一旦预算裁剪把旧轮次排除，measuredInput（上一轮实际输入）就包含不再发送的内容，
    // 继续用它会把占比算大；此时退回纯本地估算（与 plan 的轮次严格一致）。
    val measured = contextManagerEnabled && measuredInput != null && plan.droppedRounds == 0
    val contentTokens = if (measured) {
        measuredInput!! + pendingTokens
    } else {
        systemTokens + toolTokens + plan.includedTokens
    }
    val estimatedTotal = contentTokens + outputReserve
    // 累计消耗只统计对话服务端往返（用户拍板）：压缩/解析/TTS/ASR 等
    // 归入未来的「成本/用量管理」工具（memorySummaryUsage 字段保留数据，不计入累计）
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
    // 分母用纯生成耗时（首个输出增量→流结束，扣除服务端工具往返等待）；
    // 旧消息没有 netGenMillis 时回退整轮墙钟（含首字等待/思考/工具等待）。
    var timedOutput = 0
    var timedMillis = 0L
    visible.forEach { message ->
        if (message.role != "assistant" || message.status == "streaming") return@forEach
        val usage = message.usage ?: return@forEach
        val started = message.startedAt ?: return@forEach
        val finished = message.finishedAt ?: return@forEach
        if (finished <= started) return@forEach
        val netGen = message.netGenMillis?.takeIf { it > 0 } ?: (finished - started)
        timedOutput += usage.outputTokens
        timedMillis += netGen
    }
    val averageTokensPerSecond = if (timedMillis > 0) {
        (timedOutput * 1000.0 / timedMillis).roundToInt()
    } else {
        null
    }
    val rawBreakdown = ContextBreakdown(
        systemPrompt = (systemTokens - memoryTokens).coerceAtLeast(0),
        memory = memoryTokens,
        tools = toolTokens,
        userMessages = plan.rounds.sumOf { estimateUserTextTokens(it.user) },
        attachments = plan.rounds.sumOf { estimateAttachmentTokens(it.user, includeImages) },
        assistantMessages = plan.rounds.sumOf { estimateAssistantTextTokens(it.reply) },
        toolResults = plan.rounds.sumOf { estimateToolResultTokens(it.reply) },
        outputReserve = outputReserve,
    )
    // 有服务端 usage 时：总数以实测为准，分类按估算比例缩放到总数（图例相加 ≈ 已用）
    val breakdown = if (measured && rawBreakdown.contentTotal > 0) {
        rawBreakdown.scaled(contentTokens.toDouble() / rawBreakdown.contentTotal)
    } else {
        rawBreakdown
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
        breakdown = breakdown,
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
        remainingRounds = ((session.memoryUpdatedRounds ?: 0) + MEMORY_ROUND_GAP - rounds).coerceAtLeast(0),
    )
}

// ---------------------------------------------------------------------------
// 摘要（prompt 与 transcript 构造；请求由 ViewModel 发）
// ---------------------------------------------------------------------------

const val SUMMARY_SYSTEM = """你是对话摘要助手。请把用户提供的对话记录压缩成结构化长期记忆，供后续对话继续使用。
要求：
1. 不要编造、不要评价；用第三人称陈述；
2. 若同时提供了「此前记忆」，把新信息与旧记忆合并去重，输出更新后的完整记忆；
3. 严格按下面四节输出（每节一行「【小节】内容」，没有内容的节写「无」），总量不超过 800 字：
【事实】已确认的关键事实、数据、决定、结论
【偏好】用户明确的偏好、习惯、风格要求
【待办】未完成事项、约定、下一步
【背景】对话涉及的项目/场景/目标（用于理解后续问题）"""

const val SUMMARY_MAX_TOKENS = 2048
// 摘要 transcript 预算：flash 窗口 1M，128K 可一次覆盖聊天跟随档的全部历史
// （原 40K：中途开启自动整理的长对话只有最近 40K 进记忆，被裁掉的更早内容直接出桌）
private const val TRANSCRIPT_TOKEN_BUDGET = 128_000

/**
 * 摘要 prompt 构造。
 * @param sinceRounds 只摘「上次整理之后」的轮次（增量整理，参考 dsh-auto-memory 的周期沉淀）：
 *   上次整理时已覆盖的轮次不再重复送进摘要请求——省 token、摘要更聚焦。
 *   0 = 全量（首次整理 / 手动全量整理）。
 */
fun buildSummaryPrompt(messages: List<LocalMessage>, previousMemory: String?, sinceRounds: Int = 0): String? {
    // 增量：裁掉前 sinceRounds 轮（每轮 = user + 若干 assistant 分支，用 getContextRounds 对齐）
    val targetMessages = if (sinceRounds > 0) {
        val rounds = getContextRounds(messages)
        if (rounds.size > sinceRounds) {
            rounds.drop(sinceRounds).flatMap { listOfNotNull(it.user, it.reply) }
        } else {
            messages // 上次整理后没有新轮次：退回全量（保持与旧行为一致）
        }
    } else {
        messages
    }
    val entries = targetMessages.mapNotNull { message ->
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
