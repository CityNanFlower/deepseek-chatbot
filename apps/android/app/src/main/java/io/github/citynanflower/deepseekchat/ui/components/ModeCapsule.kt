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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
private fun modeIcon(mode: ModeId): Painter = when (mode) {
    ModeId.Expert -> DsIcons.diamond
    ModeId.Chat -> DsIcons.bolt
    ModeId.Create -> DsIcons.pen
}

private fun modeFullLabel(mode: ModeId): String = when (mode) {
    ModeId.Expert -> "专家模式"
    ModeId.Chat -> "极速模式"
    ModeId.Create -> "创作模式"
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
                if (active) colors.modeSelectedBottom else colors.modeCardBg,
                tween(DsTokens.transitionSlowMs),
                label = "mode-bg",
            )
            val fg by animateColorAsState(
                if (active) colors.modeSelectedText else colors.textSecondary,
                tween(DsTokens.transitionSlowMs),
                label = "mode-fg",
            )
            val border by animateColorAsState(
                if (active) colors.modeSelectedBorder else colors.border,
                tween(DsTokens.transitionSlowMs),
                label = "mode-border",
            )
            Row(
                Modifier
                    .offset(x = x)
                    .zIndex(if (active) 3f else 1f)
                    .height(height)
                    .clip(RoundedCornerShape(DsTokens.modeCardRadius))
                    .then(
                        if (active) {
                            Modifier
                                .shadow(
                                    elevation = 12.dp,
                                    shape = RoundedCornerShape(DsTokens.modeCardRadius),
                                    ambientColor = colors.modeShadow,
                                    spotColor = colors.modeShadow,
                                )
                                .background(
                                    Brush.verticalGradient(
                                        listOf(colors.modeSelectedTop, colors.modeSelectedBottom)
                                    )
                                )
                        } else {
                            Modifier.background(bg)
                        }
                    )
                    .border(1.dp, border, RoundedCornerShape(DsTokens.modeCardRadius))
                    .clickable(enabled = enabled) { if (!active) onSelect(mode) }
                    .padding(horizontal = pad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = modeIcon(mode),
                    contentDescription = null,
                    tint = fg,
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

@Composable
fun CreateTierTabs(
    selected: CreateTier,
    onSelect: (CreateTier) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(2.dp)
    ) {
        CreateTier.entries.forEach { tier ->
            val active = tier == selected
            Box(
                Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (active) Modifier.background(DsTokens.Light.staticBlue50) else Modifier)
                    .clickable(enabled = enabled) { onSelect(tier) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tier.label,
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
