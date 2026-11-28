package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.data.PricePeriod
import io.github.citynanflower.deepseekchat.data.UsageCost
import io.github.citynanflower.deepseekchat.data.UsagePricing
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.i18n.tr

private fun periodLabel(period: PricePeriod): String = when (period) {
    PricePeriod.Peak -> tr("高峰时段")
    PricePeriod.OffPeak -> tr("空闲时段")
}

/** 本轮费用卡：分类单价/用量/金额 + 总价 + 上下文占用（只在额度抽屉里展示）。 */
@Composable
fun UsageCostCard(
    cost: UsageCost?,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    if (cost == null) {
        Column(modifier.fillMaxWidth()) {
            Text(
                tr("本轮用量"),
                fontSize = (16 * scale).sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("发送消息后显示用量"),
                fontSize = (13 * scale).sp,
                color = colors.textTertiary,
            )
        }
        return
    }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("本轮消耗"),
                fontSize = (17 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.brandSoft)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(periodLabel(cost.period), fontSize = (11 * scale).sp, color = colors.brand)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "¥${UsagePricing.money(cost.total)}",
                fontSize = (16 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
        }
        Text(
            if (cost.period == PricePeriod.OffPeak) {
                tr("空闲时段价（高峰五折）")
            } else {
                tr("高峰时段价")
            } + " · " + tr("元 / 百万 tokens"),
            fontSize = (12 * scale).sp,
            lineHeight = (18 * scale).sp,
            color = colors.textTertiary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.codeBackground)
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            CostRow(tr("输入"), tr("缓存命中"), cost.rate.cacheHit, cost.cacheHitTokens, cost.cacheHitAmount)
            CostDivider()
            CostRow(tr("输入"), tr("缓存未命中"), cost.rate.cacheMiss, cost.cacheMissTokens, cost.cacheMissAmount)
            CostDivider()
            CostRow(tr("输出"), null, cost.rate.output, cost.outputTokens, cost.outputAmount)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OccupancyRing(percent)
            Spacer(Modifier.width(8.dp))
            Text(
                tr("上下文已占用 %s%%").format(percent),
                fontSize = (12 * scale).sp,
                color = colors.textTertiary,
            )
        }
    }
}

/**
 * 累计费用卡（上下文与记忆，§19.4/§25.3）：
 * 主数字 = 实际总计（含重新生成等未采用回答）；其下小字单列重新生成金额；
 * 明细与额度抽屉同构（分类用量 / 金额），只统计当前分支；底部保留「当前分支合计」。
 */
@Composable
fun CumulativeCostCard(
    cost: UsagePricing.CumulativeCost,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("累计消耗"),
                fontSize = (16 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "¥${UsagePricing.money(cost.total)}",
                fontSize = (20 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
        }
        if (cost.extraTotal > 0) {
            // 有数字但降级：不展开明细，只在与主数字同侧的小字里交代来源
            Text(
                tr("其中重新生成 ¥%s").format(UsagePricing.money(cost.extraTotal)),
                fontSize = (12 * scale).sp,
                lineHeight = (18 * scale).sp,
                color = colors.textTertiary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            tr("按每轮峰/闲价估算。"),
            fontSize = (12 * scale).sp,
            lineHeight = (18 * scale).sp,
            color = colors.textTertiary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.codeBackground)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            SummaryLine(
                tr("输入 · 缓存命中"),
                "${cost.cacheHitTokens} tokens · ¥${UsagePricing.money(cost.cacheHitAmount)}",
            )
            SummaryLine(
                tr("输入 · 缓存未命中"),
                "${cost.cacheMissTokens} tokens · ¥${UsagePricing.money(cost.cacheMissAmount)}",
            )
            SummaryLine(
                tr("输出"),
                "${cost.outputTokens} tokens · ¥${UsagePricing.money(cost.outputAmount)}",
            )
            Spacer(Modifier.height(8.dp))
            CostDivider()
            Spacer(Modifier.height(8.dp))
            SummaryLine(tr("高峰时段金额"), "¥${UsagePricing.money(cost.peakTotal)}")
            SummaryLine(tr("空闲时段金额"), "¥${UsagePricing.money(cost.offPeakTotal)}")
            SummaryLine(
                if (cost.extraTotal > 0) tr("当前分支合计") else tr("合计"),
                "¥${UsagePricing.money(cost.peakTotal + cost.offPeakTotal)}",
                emphasize = true,
            )
        }
        if (cost.extraTotal > 0) {
            Text(
                tr("总金额已含重新生成等未采用回答；上方明细仅统计当前分支。"),
                fontSize = (12 * scale).sp,
                lineHeight = (18 * scale).sp,
                color = colors.textTertiary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, emphasize: Boolean = false) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            label,
            fontSize = (13 * scale).sp,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            fontSize = (13 * scale).sp,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasize) colors.textPrimary else colors.textSecondary,
        )
    }
}

@Composable
private fun CostRow(
    title: String,
    subtitle: String?,
    price: Double,
    tokens: Int,
    amount: Double,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Column(Modifier.width(78.dp)) {
            Text(
                title,
                fontSize = (14 * scale).sp,
                lineHeight = (20 * scale).sp,
                color = colors.textPrimary,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = (11 * scale).sp,
                    lineHeight = (16 * scale).sp,
                    color = colors.textTertiary,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            DetailLine(tr("单价"), "${UsagePricing.price(price)} " + tr("元 / 百万 tokens"))
            DetailLine(tr("用量"), "$tokens tokens")
            DetailLine(tr("金额"), "¥${UsagePricing.money(amount)}")
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(Modifier.fillMaxWidth().padding(vertical = 1.5.dp)) {
        Text(
            label,
            fontSize = (11 * scale).sp,
            lineHeight = (16 * scale).sp,
            color = colors.textTertiary,
            maxLines = 1,
            modifier = Modifier.width(54.dp),
        )
        Text(
            value,
            fontSize = (12 * scale).sp,
            lineHeight = (16 * scale).sp,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CostDivider() {
    val colors = LocalDeepSeekColors.current
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.border))
}

@Composable
private fun OccupancyRing(percent: Int) {
    val colors = LocalDeepSeekColors.current
    Canvas(Modifier.size(18.dp)) {
        val stroke = 1.8.dp.toPx()
        drawCircle(color = colors.border, radius = (size.minDimension - stroke) / 2f, style = Stroke(stroke))
        drawArc(
            color = colors.brand,
            startAngle = -90f,
            sweepAngle = 360f * (percent.coerceIn(0, 100) / 100f),
            useCenter = false,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** 底部用量明细弹层（点击回答操作行的额度图标）：只展示本轮，可跳到管理器看累计。 */
@Composable
fun UsageSheet(
    cost: UsageCost?,
    percent: Int,
    onOpenManager: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x66000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
            ) {
                UsageCostCard(cost, percent)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DsButton(
                        tr("上下文与记忆"),
                        style = DsButtonStyle.Outlined,
                        onClick = onOpenManager,
                        modifier = Modifier.weight(1f),
                    )
                    DsButton(
                        tr("关闭"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
