package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale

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
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (background != null) Modifier.background(background) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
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

/** Web 窄屏设置页行标签/右值/输入框统一 15px（Settings.module.css mRowLabel/mRowValue） */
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
                fontSize = (DsTokens.fs15 * scale).sp,
                lineHeight = (22 * scale).sp,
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
            .background(colors.brandSoft),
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
            Text(
                initial,
                style = MaterialTheme.typography.labelLarge,
                color = colors.brand,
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
            .height(60.dp)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DSIconButton(
            icon = DsIcons.menu,
            contentDescription = "打开边栏",
            onClick = onMenu,
            size = 44.dp,
            iconSize = 22.dp,
            tint = colors.textPrimary,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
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

/** Web 同款开关：40x24，白色 20dp 圆钮，开启时右移 16dp。 */
@Composable
fun DSSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val offset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (on) 16.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.tween(200),
        label = "switch-knob",
    )
    Box(
        Modifier
            .size(40.dp, 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) colors.brand else colors.borderStrong)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onChange(!on) }
    ) {
        Box(
            Modifier
                .padding(start = 2.dp + offset, top = 2.dp)
                .size(20.dp)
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
                onClick = onClick,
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
            "开启新对话",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
    }
}
