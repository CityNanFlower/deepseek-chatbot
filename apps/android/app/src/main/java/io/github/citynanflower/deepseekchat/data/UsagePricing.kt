package io.github.citynanflower.deepseekchat.data

import io.github.citynanflower.deepseekchat.api.ChatModel
import io.github.citynanflower.deepseekchat.local.LocalUsage
import io.github.citynanflower.deepseekchat.local.visibleMessages
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** 官方计费时段：高峰 = 周一至周五 09:00–12:00 / 14:00–18:00（北京时间），其余为空闲。 */
enum class PricePeriod { Peak, OffPeak }

/** 元 / 百万 tokens。 */
data class TokenRate(
    val cacheHit: Double,
    val cacheMiss: Double,
    val output: Double,
) {
    fun half() = TokenRate(cacheHit / 2.0, cacheMiss / 2.0, output / 2.0)
}

data class UsageCost(
    val cacheHitTokens: Int,
    val cacheMissTokens: Int,
    val outputTokens: Int,
    val period: PricePeriod,
    val rate: TokenRate,
    val cacheHitAmount: Double,
    val cacheMissAmount: Double,
    val outputAmount: Double,
    val total: Double,
)

/**
 * 用量费用估算（对齐官方 2.10.0 额度面板）：
 * - 高峰：deepseek-flash 缓存命中 0.04、未命中 2、输出 8 元/百万 tokens；
 * - 高峰：deepseek-v4-pro 缓存命中 0.30、未命中 9、输出 27 元/百万 tokens；
 * - 空闲：全部五折（flash 0.02 / 1 / 4；pro 0.15 / 4.5 / 13.5）。
 * 法定节假日官方也按空闲计；这里未内置节假日表，按工作日时间段判断。
 */
object UsagePricing {
    private val BEIJING: ZoneId = ZoneId.of("Asia/Shanghai")
    private val FLASH_PEAK = TokenRate(0.04, 2.0, 8.0)
    private val PRO_PEAK = TokenRate(0.30, 9.0, 27.0)

    fun peakRate(model: ChatModel): TokenRate =
        if (model == ChatModel.Pro) PRO_PEAK else FLASH_PEAK

    fun periodAt(now: ZonedDateTime = ZonedDateTime.now(BEIJING)): PricePeriod {
        if (now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY) {
            return PricePeriod.OffPeak
        }
        val t = now.toLocalTime()
        val morning = !t.isBefore(LocalTime.of(9, 0)) && t.isBefore(LocalTime.of(12, 0))
        val afternoon = !t.isBefore(LocalTime.of(14, 0)) && t.isBefore(LocalTime.of(18, 0))
        return if (morning || afternoon) PricePeriod.Peak else PricePeriod.OffPeak
    }

    fun cost(
        usage: LocalUsage,
        model: ChatModel,
        now: ZonedDateTime,
    ): UsageCost {
        val period = periodAt(now)
        val peak = peakRate(model)
        val rate = if (period == PricePeriod.OffPeak) peak.half() else peak
        val hit = usage.cacheReadInputTokens
        // Anthropic 风格的 input_tokens = 未命中缓存的新输入；cache_creation 也按未命中计
        val miss = usage.inputTokens + usage.cacheCreationInputTokens
        val output = usage.outputTokens
        fun amount(tokens: Int, price: Double): Double = tokens / 1_000_000.0 * price
        val hitAmount = amount(hit, rate.cacheHit)
        val missAmount = amount(miss, rate.cacheMiss)
        val outputAmount = amount(output, rate.output)
        return UsageCost(
            cacheHitTokens = hit,
            cacheMissTokens = miss,
            outputTokens = output,
            period = period,
            rate = rate,
            cacheHitAmount = hitAmount,
            cacheMissAmount = missAmount,
            outputAmount = outputAmount,
            total = hitAmount + missAmount + outputAmount,
        )
    }

    /** 按消息创建时间判断峰/闲（长对话跨时段时逐轮计价）。 */
    fun cost(usage: LocalUsage, model: ChatModel, atMillis: Long): UsageCost {
        val at = java.time.Instant.ofEpochMilli(atMillis).atZone(BEIJING)
        return cost(usage, model, at)
    }

    fun costNow(usage: LocalUsage, model: ChatModel): UsageCost =
        cost(usage, model, ZonedDateTime.now(BEIJING))

    /** 累计费用：每条回答按各自发生时刻的峰/闲价分别计价后求和。 */
    data class CumulativeCost(
        val total: Double,
        val peakTotal: Double,
        val offPeakTotal: Double,
        val cacheHitTokens: Int,
        val cacheMissTokens: Int,
        val outputTokens: Int,
        /** 分类金额（当前分支，逐轮按峰/闲价计价后求和） */
        val cacheHitAmount: Double = 0.0,
        val cacheMissAmount: Double = 0.0,
        val outputAmount: Double = 0.0,
        /** 当前分支之外（重新生成/继续生成/修改提问放弃的回答）的额外金额；明细字段仍按当前分支 */
        val extraTotal: Double = 0.0,
    )

    /** 消息自身记录的模型（混合标准/强化会话按各自档位计价）；缺失时回退会话当前模型 */
    fun modelFor(message: io.github.citynanflower.deepseekchat.local.LocalMessage, fallback: ChatModel): ChatModel =
        when (message.model) {
            ChatModel.Pro.wire -> ChatModel.Pro
            ChatModel.Flash.wire -> ChatModel.Flash
            else -> fallback
        }

    fun sessionCost(messages: List<io.github.citynanflower.deepseekchat.local.LocalMessage>, model: ChatModel): CumulativeCost {
        var total = 0.0
        var peak = 0.0
        var offPeak = 0.0
        var hit = 0
        var miss = 0
        var output = 0
        var hitAmount = 0.0
        var missAmount = 0.0
        var outputAmount = 0.0
        messages.forEach { message ->
            val usage = message.usage ?: return@forEach
            // 每条消息按它自己当时的模型计价：混合标准/强化的会话累计金额才正确
            val cost = cost(usage, modelFor(message, model), message.createdAt)
            total += cost.total
            if (cost.period == PricePeriod.Peak) peak += cost.total else offPeak += cost.total
            hit += cost.cacheHitTokens
            miss += cost.cacheMissTokens
            output += cost.outputTokens
            hitAmount += cost.cacheHitAmount
            missAmount += cost.cacheMissAmount
            outputAmount += cost.outputAmount
        }
        return CumulativeCost(
            total = total,
            peakTotal = peak,
            offPeakTotal = offPeak,
            cacheHitTokens = hit,
            cacheMissTokens = miss,
            outputTokens = output,
            cacheHitAmount = hitAmount,
            cacheMissAmount = missAmount,
            outputAmount = outputAmount,
        )
    }

    /**
     * 会话累计：total 按所有回答（含被放弃分支）算实际消耗；
     * 明细 tokens / 峰闲金额仍只按当前可见分支，避免明细与主数字口径混淆。
     */
    fun sessionCost(
        session: io.github.citynanflower.deepseekchat.local.LocalSession,
        model: ChatModel,
    ): CumulativeCost {
        val branch = sessionCost(session.visibleMessages(), model)
        val all = sessionCost(session.messages, model)
        // 累计消耗只统计对话往返（用户拍板）；压缩等费用归入未来的成本管理工具
        return branch.copy(
            total = all.total,
            extraTotal = (all.total - branch.total).coerceAtLeast(0.0),
        )
    }

    /** 金额格式：去掉多余的 0，最多 6 位小数（官方面板为 8 位，这里保留可读精度）。 */
    fun money(value: Double): String {
        if (value <= 0.0) return "0"
        val text = String.format(Locale.US, "%.6f", value)
        return text.trimEnd('0').trimEnd('.')
    }

    /** 单价显示：两位小数（0.02 / 1 / 8 等）。 */
    fun price(value: Double): String {
        val text = String.format(Locale.US, "%.2f", value)
        return text.trimEnd('0').trimEnd('.')
    }
}
