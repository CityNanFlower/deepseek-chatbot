package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalHaptics
import io.github.citynanflower.deepseekchat.voice.DsHaptics
import io.github.citynanflower.deepseekchat.voice.HapticPattern
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 组件内统一取震动回调：设置关闭时为空操作，调用点不需要再判空。
 * 只在「用户主动操作已生效」时触发，滚动/流式渲染不触发。
 */
@Composable
fun rememberHaptics(): (HapticPattern) -> Unit {
    val enabled = LocalHaptics.current
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(enabled, context) {
        { pattern -> DsHaptics.perform(context, pattern, enabled) }
    }
}

/**
 * token 数量压缩显示：<1000 原样；K（整数优先，否则一位小数）；进位换算 1000K=1M、1000M=1B（两位小数）。
 * 档位上界取在「四舍五入后恰好进位」之前（999.4K / 999.4M），
 * 避免 999,950 显示成 1000.0K、999,995,000 显示成 1000.00M 的怪数字。
 */
fun formatTokens(value: Int): String = when {
    value >= 999_995_000 -> String.format(java.util.Locale.US, "%.2fB", value / 1_000_000_000.0)
    value >= 999_500 -> String.format(java.util.Locale.US, "%.2fM", value / 1_000_000.0)
    value >= 1_000 -> {
        val k = value / 1000.0
        if (kotlin.math.abs(k - kotlin.math.round(k)) < 0.05) {
            "${kotlin.math.round(k).toInt()}K"
        } else {
            String.format(java.util.Locale.US, "%.1fK", k)
        }
    }
    else -> value.toString()
}

@Composable
fun DSIconButton(
    icon: Painter,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color? = null,
    background: Color? = null,
    enabled: Boolean = true,
    rotation: Float = 0f,
) {
    val colors = LocalDeepSeekColors.current
    val haptic = rememberHaptics()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (background != null) Modifier.background(background) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(HapticPattern.Tap)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(iconSize)
                .rotate(rotation),
            tint = (tint ?: colors.textPrimary).copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}

@Composable
fun DSPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: Painter? = null,
    filled: Boolean = false,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (filled) colors.brand else Color.Transparent)
            .border(
                width = if (filled) 0.dp else 1.dp,
                color = if (filled) Color.Transparent else colors.border,
                shape = RoundedCornerShape(22.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            Icon(
                painter = leading,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (filled) Color.White else colors.textPrimary,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (filled) Color.White else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DSSectionLabel(text: String, modifier: Modifier = Modifier) {
    val scale = LocalFontScale.current
    Text(
        text = text,
        fontSize = (DsTokens.fs13 * scale).sp,
        lineHeight = (18 * scale).sp,
        color = LocalDeepSeekColors.current.textTertiary,
        modifier = modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

/** 设置页行标签（官方实测 fs15）：与正文 fs16 双轨 */
@Composable
fun DsRowTextStyle(): TextStyle {
    val scale = LocalFontScale.current
    return TextStyle(fontSize = (DsTokens.fs15 * scale).sp, lineHeight = (22 * scale).sp)
}

/** Web 窄屏设置页说明/副标题统一 12px/18px（description/groupNote） */
@Composable
fun DsCaptionTextStyle(): TextStyle {
    val scale = LocalFontScale.current
    return TextStyle(fontSize = (DsTokens.fs12 * scale).sp, lineHeight = (18 * scale).sp)
}

@Composable
fun DSCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
    ) {
        Column { content() }
    }
}

@Composable
fun DSRow(
    icon: Painter? = null,
    label: String,
    value: String? = null,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (danger) colors.danger else colors.textSecondary,
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            fontSize = (DsTokens.fs15 * scale).sp,
            lineHeight = (22 * scale).sp,
            color = if (danger) colors.danger else colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Text(
                text = value,
                fontSize = (DsTokens.fs14 * scale).sp,
                lineHeight = (20 * scale).sp,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun DSDivider(modifier: Modifier = Modifier, inset: Dp = 46.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = inset)
            .height(1.dp)
            .background(LocalDeepSeekColors.current.border)
    )
}

@Composable
fun DSAvatar(path: String?, name: String, size: Dp = 32.dp) {
    val colors = LocalDeepSeekColors.current
    val initial = name.trim().take(1).ifBlank { "U" }.uppercase()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        if (path != null) {
            coil3.compose.AsyncImage(
                model = java.io.File(path),
                contentDescription = null,
                modifier = Modifier.size(size).clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        } else {
            androidx.compose.material3.Text(
                initial,
                // 字号随头像直径缩放（32dp → 14sp；搜索命中小头像 → 约 6sp）
                fontSize = (size.value * 0.44f * LocalFontScale.current).sp,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun DSTopBar(
    title: String,
    onMenu: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    val colors = LocalDeepSeekColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            // 官方 AppTopBar 内容高 52dp
            .height(52.dp)
            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DSIconButton(
            // 官方 ic_menu_outline_24：线更短更细（22dp 渲染，ink≈16.4dp/线宽1.65dp）
            icon = DsIcons.offMenu,
            contentDescription = tr("打开边栏"),
            onClick = onMenu,
            size = 44.dp,
            iconSize = 22.dp,
            tint = colors.textPrimary,
        )
        androidx.compose.material3.Text(
            text = title,
            // 官方聊天顶栏标题：17sp/26sp W500
            fontSize = (17 * LocalFontScale.current).sp,
            lineHeight = (26 * LocalFontScale.current).sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        actions()
    }
}

@Composable
fun DSBadge(text: String, tint: Color? = null) {
    val colors = LocalDeepSeekColors.current
    val color = tint ?: colors.brand
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/**
 * Web 同款确认弹窗（对齐 base/Modal.module.css）：
 * 380dp 卡片（22/24 内边距、24 圆角、层底色、柔阴影），标题 fs16 w600，
 * 右上角 34dp 浅灰圆形关闭键（与设置页返回键同款）。
 */
@Composable
fun DSDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    closable: Boolean = true,
) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides NoIndication) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    // 弹窗整体限高（内容超出的部分由调用方在内部滚动），卡片不会被长文本无限拉长
    val screenHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    // window 级弹层：任何滚动容器里调用都盖满全屏（对齐 Web createPortal 行为）
    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        onDismissRequest = onDismiss,
    ) {
        Box(
        Modifier
            .fillMaxSize()
            .background(if (isDark) Color(0x99000000) else Color(0x5C000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 380.dp)
                .heightIn(max = (screenHeightDp * 0.78f).dp)
                .padding(horizontal = 16.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000),
                )
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    fontSize = (DsTokens.fs16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                // 34dp 浅灰圆形关闭键（与设置页返回键同款）；closable=false 时无（Web Modal 默认）
                if (closable) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.hover)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismiss,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = DsIcons.close,
                            contentDescription = tr("关闭"),
                            modifier = Modifier.size(14.dp),
                            tint = colors.textSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
            footer?.let {
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    // 按钮之间留 12dp（旧版取消/保存贴在一起）
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) { it() }
            }
        }
        }
    }
        }
}

/**
 * 服务协议图标（对齐 Web IconAgreementOutline16）：纸 + 右下笔，
 * 中间用「底色粗线」断开纸角与笔（Web 用 stroke: var(--dsw-alias-bg-base) 的 halo 路径）。
 */
@Composable
fun AgreementHaloIcon(size: Dp = 16.dp, modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val unit = this.size.width / 16f
        val stroke = 1.4f * unit
        val ink = colors.textPrimary
        drawIntoCanvas { canvasCompat ->
            val canvas = canvasCompat.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                style = android.graphics.Paint.Style.STROKE
            }
            // 纸：圆角矩形 (2.6, 2.2, 11.0, 13.8) rx 2
            paint.strokeWidth = stroke
            paint.color = ink.toArgb()
            canvas.drawRoundRect(
                android.graphics.RectF(2.6f * unit, 2.2f * unit, 11f * unit, 13.8f * unit),
                2f * unit,
                2f * unit,
                paint,
            )
            // 行：M5 5.2H8.4 / M5 8H7.4
            paint.strokeCap = android.graphics.Paint.Cap.ROUND
            canvas.drawLine(5f * unit, 5.2f * unit, 8.4f * unit, 5.2f * unit, paint)
            canvas.drawLine(5f * unit, 8f * unit, 7.4f * unit, 8f * unit, paint)
            // halo：底色粗线，把笔压住的纸角断开
            paint.color = colors.background.toArgb()
            paint.strokeWidth = 2.6f * unit
            canvas.drawLine(9.4f * unit, 14.8f * unit, 14.6f * unit, 9.6f * unit, paint)
            // 笔：填充路径
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = ink.toArgb()
            val path = android.graphics.Path().apply {
                moveTo(10.2f * unit, 13.9f * unit)
                lineTo(14.4f * unit, 9.7f * unit)
                cubicTo(
                    14.7f * unit, 9.4f * unit, 15.2f * unit, 9.4f * unit, 15.5f * unit, 9.7f * unit,
                )
                cubicTo(
                    15.8f * unit, 10f * unit, 15.8f * unit, 10.5f * unit, 15.5f * unit, 10.8f * unit,
                )
                lineTo(11.3f * unit, 15f * unit)
                lineTo(9.5f * unit, 15.4f * unit)
                close()
            }
            canvas.drawPath(path, paint)
        }
    }
}

/**
 * 内嵌滚动区域：滑到顶/底后消费剩余滚动，不再把整页/外层列表带着动。
 * 只影响手势发生在该区域内的滚动；区域外照常滚动页面。
 */
fun Modifier.blockParentScroll(): Modifier = nestedScroll(
    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
        override fun onPostScroll(
            consumed: androidx.compose.ui.geometry.Offset,
            available: androidx.compose.ui.geometry.Offset,
            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
        ): androidx.compose.ui.geometry.Offset = available
    },
)

/**
 * CSS 多层柔和阴影（box-shadow: x y blur color, ...）：每层一张模糊圆角矩形，
 * 用于复刻 Web 的多层阴影（elevation 阴影达不到同样的柔和/染色效果）。
 * specs = [(offsetY, blur, color), ...]，正序叠放。
 */
@Composable
fun CssSoftShadow(
    specs: List<Triple<Dp, Dp, Color>>,
    radius: Dp,
    modifier: Modifier = Modifier,
    /** 画布四周预留的投影空间（菜单用）：阴影矩形从 inset 处开始 */
    inset: Dp = 0.dp,
) {
    androidx.compose.foundation.Canvas(modifier) {
        drawIntoCanvas { canvasCompat ->
            val canvas = canvasCompat.nativeCanvas
            val pad = inset.toPx()
            val paint = android.graphics.Paint().apply { isAntiAlias = true }
            specs.forEach { (dy, blur, color) ->
                paint.reset()
                paint.isAntiAlias = true
                paint.maskFilter = android.graphics.BlurMaskFilter(
                    blur.toPx() * 0.62f,
                    android.graphics.BlurMaskFilter.Blur.NORMAL,
                )
                paint.color = color.toArgb()
                canvas.drawRoundRect(
                    android.graphics.RectF(
                        pad,
                        pad + dy.toPx(),
                        size.width - pad,
                        size.height - pad + dy.toPx(),
                    ),
                    radius.toPx(),
                    radius.toPx(),
                    paint,
                )
            }
        }
    }
}

/** Web 同款开关：40x24，白色 20dp 圆钮，开启时右移 16dp。 */
@Composable
fun DSSwitch(on: Boolean, onChange: (Boolean) -> Unit, hapticEnabled: Boolean = true) {
    val haptic = rememberHaptics()
    // 复刻版开关参数：52×32dp 胶囊，ON 绿 #22C55E / OFF 灰 #E5E5E5，白钮 24dp、边距 4、行程 20、160ms
    val offset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (on) 24.dp else 4.dp,
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "switch-knob",
    )
    val track by animateColorAsState(
        targetValue = if (on) Color(0xFF22C55E) else Color(0xFFE5E5E5),
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "switch-track",
    )
    Box(
        Modifier
            .size(52.dp, 32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(track)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                // 「震动反馈」开关自身关闭时不再震（否则会有「关了还震一下」的观感）
                if (hapticEnabled) haptic(HapticPattern.Select)
                onChange(!on)
            }
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .padding(vertical = 4.dp)
                .size(24.dp)
                .shadow(1.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/** 侧栏「开启新对话」卡片：40dp 高、全圆角、透明蓝描边、多层柔和阴影。 */
@Composable
fun NewChatButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    val haptic = rememberHaptics()
    Row(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .shadow(
                elevation = 3.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = Color(0x146A6F75),
                spotColor = Color(0x174868B2),
            )
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, Color(0x00679EFE), RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(HapticPattern.Tap)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = DsIcons.newChat,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = colors.textPrimary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr("开启新对话"),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
    }
}
