package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.chat.CAPSULE_MODE_ORDER
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

/** 官方 demo 口径：闪电/钻石/笔均为黄色填充，笔尾用品牌蓝 */
private val modeIconYellow = Color(0xFFFFB700)
private val modePenTail = Color(0xFF4D6BFE)

@Composable
private fun modeIcon(mode: ModeId): Painter = when (mode) {
    ModeId.Expert -> DsIcons.diamondFill
    ModeId.Chat -> DsIcons.boltFill
    ModeId.Create -> DsIcons.penFillDual
}

private fun modeFullLabel(mode: ModeId): String = when (mode) {
    ModeId.Expert -> tr("专家模式")
    ModeId.Chat -> tr("极速模式")
    ModeId.Create -> tr("创作模式")
}

/**
 * 欢迎页模式选择（与 Web `ModeCapsule` 完全一致）：
 * 三张卡在同一水平线轮换，选中卡居中、稍大、浅蓝渐变 + 立体阴影；
 * 左右两张卡偏移 ±102dp，切换时按循环顺序轮换。
 */
@Composable
fun ModeCapsule(
    selected: ModeId,
    onSelect: (ModeId) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val english = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    val haptic = rememberHaptics()
    Box(
        modifier
            .width(DsTokens.modeStageWidthMobile)
            .height(DsTokens.modeStageHeight),
        contentAlignment = Alignment.Center,
    ) {
        CAPSULE_MODE_ORDER.forEach { mode ->
            val index = CAPSULE_MODE_ORDER.indexOf(mode)
            val selectedIndex = CAPSULE_MODE_ORDER.indexOf(selected)
            val slot = (index - selectedIndex + CAPSULE_MODE_ORDER.size) % CAPSULE_MODE_ORDER.size
            val active = slot == 0
            val targetX = when (slot) {
                0 -> 0.dp
                1 -> DsTokens.modeOffsetMobile
                else -> -DsTokens.modeOffsetMobile
            }
            val x by animateDpAsState(
                targetValue = targetX,
                animationSpec = tween(
                    DsTokens.modeTransformMs,
                    easing = androidx.compose.animation.core.CubicBezierEasing(
                        DsTokens.modeEase[0], DsTokens.modeEase[1],
                        DsTokens.modeEase[2], DsTokens.modeEase[3],
                    ),
                ),
                label = "mode-x",
            )
            val height by animateDpAsState(
                if (active) DsTokens.modeSelectedHeight else DsTokens.modeCardHeight,
                tween(DsTokens.transitionSlowMs),
                label = "mode-h",
            )
            val pad by animateDpAsState(
                if (active) DsTokens.modePadSelected else DsTokens.modePad,
                tween(DsTokens.transitionSlowMs),
                label = "mode-pad",
            )
            val bg by animateColorAsState(
                if (active) {
                    colors.modeSelectedBottom
                } else {
                    // 不描边：未选中卡用极浅灰底与页面区分（深色沿用 modeCardBg）
                    if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                        colors.modeCardBg
                    } else {
                        colors.codeBackground
                    }
                },
                tween(DsTokens.transitionSlowMs),
                label = "mode-bg",
            )
            val fg by animateColorAsState(
                if (active) colors.modeSelectedText else colors.textSecondary,
                tween(DsTokens.transitionSlowMs),
                label = "mode-fg",
            )
            // 选中卡/未选中卡都不画描边（用户要求去掉黑色描边），靠底色与阴影区分
            val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
            Box(
                Modifier
                    .offset(x = x)
                    .zIndex(if (active) 3f else 1f)
                    .graphicsLayer { alpha = if (active) 1f else 0.8f }
                    .height(height),
            ) {
                if (active) {
                    // box-shadow: 0 8px 20px rgba(57,100,254,0.16), 0 2px 6px rgba(72,104,178,0.1)
                    CssSoftShadow(
                        specs = if (isDark) {
                            listOf(Triple(8.dp, 20.dp, Color(0x73000000)))
                        } else {
                            listOf(
                                Triple(8.dp, 20.dp, Color(0x293964FE)),
                                Triple(2.dp, 6.dp, Color(0x1A4868B2)),
                            )
                        },
                        radius = DsTokens.modeCardRadius,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                Box(
                    Modifier
                        // 只撑满槽位高度；宽度仍由内容（文字+padding）决定，避免整张卡铺满舞台
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(DsTokens.modeCardRadius))
                        .then(
                            if (active) {
                                Modifier.background(
                                    Brush.verticalGradient(
                                        listOf(colors.modeSelectedTop, colors.modeSelectedBottom)
                                    )
                                )
                            } else {
                                Modifier.background(bg)
                            }
                        )
                        .clickable(enabled = enabled) {
                            if (!active) {
                                haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Select)
                                onSelect(mode)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) {
                        // inset 0 1px 0 rgba(255,255,255,0.7)：顶边高光（光感）
                        // matchParentSize 不参与测量，避免 fillMaxWidth 把 wrap-content 卡片撑满舞台
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to if (isDark) Color(0x24FFFFFF) else Color(0xB3FFFFFF),
                                        0.02f to Color.Transparent,
                                    ),
                                ),
                        )
                    }
                    Row(
                        Modifier.padding(horizontal = pad),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = modeIcon(mode),
                            contentDescription = null,
                            // 专家钻石（黄底奶白切面）与创作双色笔都使用自身配色，不套单色 tint，
                            // 否则切面/笔尾线条会被同一色覆盖而消失
                            tint = if (mode == ModeId.Create || mode == ModeId.Expert) {
                                Color.Unspecified
                            } else {
                                modeIconYellow
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = modeFullLabel(mode),
                            fontSize = (if (active) DsTokens.fs15 else DsTokens.fs14).sp * scale,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            color = fg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreateTierTabs(
    selected: CreateTier,
    onSelect: (CreateTier) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val haptic = rememberHaptics()
    Row(
        modifier
            // 与「深度思考」芯片同高，且不再用黑色描边
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .padding(2.dp)
    ) {
        CreateTier.entries.forEach { tier ->
            val active = tier == selected
            Box(
                Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (active) Modifier.background(colors.brandSoft) else Modifier)
                    .clickable(enabled = enabled) {
                        haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Select)
                        onSelect(tier)
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr(tier.label),
                    fontSize = (DsTokens.fs13 * scale).sp,
                    lineHeight = (20 * scale).sp,
                    color = if (active) colors.brand else colors.textSecondary,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun ModeChip(
    icon: Painter?,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(colors.brandSoft)
                        .border(1.dp, colors.brandSoftBorder, RoundedCornerShape(16.dp))
                } else Modifier
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (selected) colors.brand else colors.textSecondary,
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.brand else colors.textSecondary,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
fun SoftChip(text: String, color: Color? = null, modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    val tint = color ?: colors.textSecondary
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.09f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
