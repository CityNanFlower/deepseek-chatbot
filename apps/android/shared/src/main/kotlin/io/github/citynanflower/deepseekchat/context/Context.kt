package io.github.citynanflower.deepseekchat.context

import io.github.citynanflower.deepseekchat.chat.ContextRound
import io.github.citynanflower.deepseekchat.chat.buildSystemPrompt
import io.github.citynanflower.deepseekchat.chat.getContextRounds
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.LocalUsage
import io.github.citynanflower.deepseekchat.local.bool
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.visibleMessages
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 上下文预算（对齐 Web 的 context 模块）：默认日常档，只裁掉最旧的整轮。
 */
enum class ContextBudgetId(val wire: String, val label: String, val desc: String) {
    Conservative("conservative", "保守", "32K / 10 轮"),
    Daily("daily", "日常", "64K / 20 轮"),
    Large("large", "大窗口", "128K / 30 轮");

    companion object {
        fun from(value: String?): ContextBudgetId = entries.firstOrNull { it.wire == value } ?: Daily
    }
}

data class ContextLimits(
    val softLimit: Int,
    val compressHint: Int,
    val recentRounds: Int,
    val dialogueBudget: Int,
    val outputReserve: Int,
    val hardLimit: Int,
)

fun limitsFor(id: ContextBudgetId): ContextLimits = when (id) {
    ContextBudgetId.Conservative -> ContextLimits(32_000, 24_000, 10, 12_000, 8_000, 1_048_576)
    ContextBudgetId.Daily -> ContextLimits(64_000, 48_000, 20, 24_000, 8_000, 1_048_576)
    ContextBudgetId.Large -> ContextLimits(128_000, 96_000, 30, 64_000, 8_000, 1_048_576)
}

const val IMAGE_TOKEN_ESTIMATE = 1024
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
    val atRoundLimit: Boolean,
    val atTokenLimit: Boolean,
)

fun estimateRoundTokens(round: ContextRound, includeImages: Boolean): Int =
    estimateMessageTokens(round.user, includeImages) + estimateMessageTokens(round.reply, includeImages)

fun selectContextRounds(
    rounds: List<ContextRound>,
    maxRounds: Int,
    dialogueBudget: Int,
    includeImages: Boolean,
): ContextPlan {
    val selected = ArrayList<ContextRound>()
    var included = 0
    var atTokenLimit = false
    for (index in rounds.indices.reversed()) {
        if (selected.size >= maxRounds) break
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
        atRoundLimit = rounds.size > maxRounds,
        atTokenLimit = atTokenLimit,
    )
}

fun dialogueBudgetFor(systemTokens: Int, limits: ContextLimits): Int =
    minOf(limits.dialogueBudget, maxOf(8_000, limits.softLimit - limits.outputReserve - systemTokens))

data class ContextUsage(
    val budgetId: ContextBudgetId,
    val limits: ContextLimits,
    val plan: ContextPlan,
    val systemTokens: Int,
    val memoryTokens: Int,
    val outputReserve: Int,
    val contentTokens: Int,
    val estimatedTotal: Int,
    val percent: Int,
    val shouldCompact: Boolean,
    val overSoftLimit: Boolean,
    val lastUsage: LocalUsage?,
)

fun analyzeSessionContext(
    session: LocalSession,
    budgetId: ContextBudgetId,
    contextManagerEnabled: Boolean,
): ContextUsage {
    val limits = limitsFor(budgetId)
    val visible = session.visibleMessages()
    val profile = resolveSessionProfile(session.modeId, session.createModel)
    val includeImages = modelSupportsVision(profile.model)
    val system = buildSystemPrompt(session, includeMemory = contextManagerEnabled)
    val systemTokens = estimateTextTokens(system)
    val rounds = getContextRounds(visible)
    val plan = if (contextManagerEnabled) {
        selectContextRounds(
            rounds = rounds,
            maxRounds = limits.recentRounds,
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
            atRoundLimit = false,
            atTokenLimit = false,
        )
    }
    val memoryTokens = if (contextManagerEnabled) estimateTextTokens(session.memory.orEmpty()) else 0
    val outputReserve = limits.outputReserve
    val contentTokens = systemTokens + plan.includedTokens
    val estimatedTotal = contentTokens + outputReserve
    val lastUsage = visible.lastOrNull { it.role == "assistant" && it.usage != null }?.usage
    return ContextUsage(
        budgetId = budgetId,
        limits = limits,
        plan = plan,
        systemTokens = systemTokens,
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
