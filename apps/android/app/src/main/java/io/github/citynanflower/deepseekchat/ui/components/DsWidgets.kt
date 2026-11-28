package io.github.citynanflower.deepseekchat.ui.components

import io.github.citynanflower.deepseekchat.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale

/** 胶囊按钮（对齐 Web base/Button.module.css）：radius 4096、高 40、fs14 w500、min-width 72 */
@Composable
fun DsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: DsButtonStyle = DsButtonStyle.Primary,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val haptic = rememberHaptics()
    val bg = when (style) {
        DsButtonStyle.Primary -> colors.brand
        DsButtonStyle.Outlined -> Color.Transparent
        DsButtonStyle.Danger -> colors.danger
    }
    val fg = when (style) {
        DsButtonStyle.Primary, DsButtonStyle.Danger -> Color.White
        DsButtonStyle.Outlined -> colors.textPrimary
    }
    Box(
        modifier
            // 禁用态必须可见地「置灰」（原来只拦点击，视觉与可点态一致 → 用户误以为没生效）
            .alpha(if (enabled) 1f else 0.35f)
            .defaultMinSize(minWidth = 72.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .then(
                if (style == DsButtonStyle.Outlined) {
                    Modifier.border(1.dp, colors.border, RoundedCornerShape(50))
                } else Modifier
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(text),
            fontSize = (DsTokens.fs14 * scale).sp,
            lineHeight = (22 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

enum class DsButtonStyle { Primary, Outlined, Danger }

/**
 * 菜单容器（对齐 Web base/Menu.module.css）：radius 12、padding 4、柔和多层阴影。
 * 不使用 Material DropdownMenu 的 elevation（底边生硬），改为四周留白的 CssSoftShadow + 浅灰细边框。
 * anchor 为触发控件在窗口中的 bounds（调用方 onGloballyPositioned 上报）。
 */
@Composable
fun DsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    offset: androidx.compose.ui.unit.DpOffset = androidx.compose.ui.unit.DpOffset.Zero,
    anchor: androidx.compose.ui.geometry.Rect? = null,
    /** 菜单右缘对齐触发控件右缘（会话列表「…」）；默认左缘对齐（预设/体裁胶囊） */
    anchorAlignEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
if (!expanded || anchor == null) return
    val colors = LocalDeepSeekColors.current
    val density = LocalDensity.current
    val shadowPad = 22.dp
    // 用 PopupPositionProvider 精确落点：Popup(alignment, offset) 的坐标基准不可靠
    // （实测卡片比计算位置低约 50dp，菜单离被选对象太远）。这里以窗口坐标直接定位，
    // 并按菜单真实尺寸做上下翻转与屏幕内夹取。
    val provider = androidx.compose.runtime.remember(anchor, offset, anchorAlignEnd, density) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val pad = with(density) { shadowPad.toPx() }.toInt()
                val cardW = popupContentSize.width - pad * 2
                val cardH = popupContentSize.height - pad * 2
                val margin = with(density) { 8.dp.toPx() }.toInt()
                val ox = with(density) { offset.x.toPx() }.toInt()
                val oy = with(density) { offset.y.toPx() }.toInt()
                var x = if (anchorAlignEnd) anchor.right.toInt() - cardW + ox else anchor.left.toInt() + ox
                x = x.coerceIn(margin, (windowSize.width - cardW - margin).coerceAtLeast(margin))
                // 优先贴在锚点下方；下方放不下就翻到上方；两端都放不下时夹在屏幕内
                var y = anchor.bottom.toInt() + oy
                if (y + cardH > windowSize.height - margin) y = anchor.top.toInt() - cardH - oy
                y = y.coerceIn(margin, (windowSize.height - cardH - margin).coerceAtLeast(margin))
                return androidx.compose.ui.unit.IntOffset(x - pad, y - pad)
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = provider,
        properties = androidx.compose.ui.window.PopupProperties(
            focusable = true,
            dismissOnClickOutside = true,
        ),
        onDismissRequest = onDismiss,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides NoIndication,
        ) {
            // 外层 22dp 留白给柔和投影展开（与 provider 的 pad 偏移成对，不改变卡片落点）
            Box(Modifier.padding(shadowPad)) {
                Column(
                    modifier
                        // 宽度贴合菜单内容（最宽项决定），并夹在 132–280dp 之间
                        .widthIn(min = 132.dp, max = 280.dp)
                        .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                        // 真实柔和投影（四周 22dp 留白足够铺开），不再用可见描边做边界
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(12.dp),
                            clip = false,
                            ambientColor = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0x66000000) else Color(0x1F000000),
                            spotColor = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0x66000000) else Color(0x1A000000),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(
                            1.dp,
                            colors.border.copy(
                                alpha = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) 0.35f else 0.1f,
                            ),
                            RoundedCornerShape(12.dp),
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(4.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * 长按操作菜单：官方样式浮层（200dp 白卡、12 圆角、行高 46、18dp 图标 + 15sp 文字）。
 * anchorPoint 非空时锚定按压点（官方行为：水平居中于按压点、优先在按压点上方展开，
 * 越界自动翻转并夹在屏幕内）；为空时保持底部居中（设置页预设管理用）。
 */
@Composable
fun DsActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    anchor: androidx.compose.ui.unit.IntOffset = androidx.compose.ui.unit.IntOffset.Zero,
    anchorPoint: Offset? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
if (!expanded) return
    val colors = LocalDeepSeekColors.current
    val density = LocalDensity.current
    val shadowPad = 28.dp
    // 与 DsMenu 同一套精确定位：anchorPoint 为按压点的窗口坐标。
    // 有按压点：以按压点水平居中，优先放在上方，放不下翻到下方（贴住被长按的对象）；
    // 无按压点：贴窗口底部居中（预设管理等旧路径）。
    val provider = androidx.compose.runtime.remember(anchorPoint, anchor, density) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val pad = with(density) { shadowPad.toPx() }.toInt()
                val cardW = popupContentSize.width - pad * 2
                val cardH = popupContentSize.height - pad * 2
                val margin = with(density) { 8.dp.toPx() }.toInt()
                if (anchorPoint == null) {
                    // 旧路径：offset 由调用方给（相对窗口左下），保留原行为
                    return androidx.compose.ui.unit.IntOffset(
                        anchor.x,
                        (windowSize.height - popupContentSize.height + anchor.y).coerceAtLeast(0),
                    )
                }
                val gap = with(density) { 12.dp.toPx() }.toInt()
                val x = (anchorPoint.x.toInt() - cardW / 2)
                    .coerceIn(margin, (windowSize.width - cardW - margin).coerceAtLeast(margin))
                var y = anchorPoint.y.toInt() - cardH - gap
                if (y < margin) y = anchorPoint.y.toInt() + gap
                y = y.coerceIn(margin, (windowSize.height - cardH - margin).coerceAtLeast(margin))
                return androidx.compose.ui.unit.IntOffset(x - pad, y - pad)
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = provider,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        onDismissRequest = onDismiss,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides NoIndication) {
            // 外层留 28dp 给柔和投影展开，替代 Material elevation 生硬的底边
            Box(Modifier.padding(shadowPad)) {
                val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
                Column(
                    modifier
                        .width(200.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(12.dp),
                            clip = false,
                            ambientColor = if (isDark) Color(0x66000000) else Color(0x1F000000),
                            spotColor = if (isDark) Color(0x66000000) else Color(0x1A000000),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(
                            1.dp,
                            colors.border.copy(alpha = if (isDark) 0.35f else 0.1f),
                            RoundedCornerShape(12.dp),
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(4.dp),
                    content = content,
                )
            }
        }
    }
}

/** 长按菜单项：44dp 行、18dp 图标 + 8dp 间距 + 15sp 文字 */
@Composable
fun DsActionMenuItem(
    label: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.painter.Painter? = null,
    danger: Boolean = false,
    tint: Color? = null,
    divider: Boolean = false,
) {
    if (divider) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(0.5.dp).background(LocalDeepSeekColors.current.border))
    }
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val haptic = rememberHaptics()
    val fg = when {
        danger -> colors.danger
        tint != null -> tint
        else -> colors.textPrimary
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(label),
            fontSize = (15 * scale).sp,
            lineHeight = (22 * scale).sp,
            color = fg,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 菜单项：padding 8/10、radius 8、fs14/24、gap 8、icon 16；selected 右侧打勾 */
@Composable
fun DsMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.painter.Painter? = null,
    selected: Boolean = false,
    danger: Boolean = false,
    /** 与上一项之间的分隔线（官方会话菜单逐项分隔；菜单首项不传） */
    divider: Boolean = false,
) {
    val colors = LocalDeepSeekColors.current
    if (divider) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(0.5.dp)
                .background(colors.border),
        )
    }
    val scale = LocalFontScale.current
    val haptic = rememberHaptics()
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap)
                    onClick()
                },
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (danger) colors.danger else colors.textPrimary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            fontSize = (DsTokens.fs14 * scale).sp,
            lineHeight = (24 * scale).sp,
            color = if (danger) colors.danger else colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                DsIcons.check,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * 全局黑 toast：屏幕正中（水平+垂直居中），fit-content、padding 12/18、radius 12、
 * fs14/22、黑底白字、150ms 淡入淡出。所有页面/弹层共用，避免出现「贴顶」与「居中」两套。
 */
@Composable
fun DsToast(message: String?, modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    // 退出动画期间保留最后一条文案，避免先变成空 toast 再淡出
    var lastMessage by remember { mutableStateOf<String?>(message) }
    LaunchedEffect(message) { if (message != null) lastMessage = message }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.padding(horizontal = 48.dp),
        ) {
            Box(
                Modifier
                    .widthIn(max = 480.dp)
                    .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.toast)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr(lastMessage.orEmpty()),
                    fontSize = (DsTokens.fs14 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    color = colors.onToast,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 居中黑底白字小弹窗（官方「检查更新」结果/自动朗读开关提示同款）：
 * 圆角 12、padding 18/9、fs14/22、150ms 淡入淡出；自动消失由调用方计时。
 */
@Composable
fun DsCenterTip(message: String?, modifier: Modifier = Modifier) {
    val scale = LocalFontScale.current
    // 与 DsToast 同口径：退出动画期间保留最后一条文案，避免先变成空框再淡出
    var lastMessage by remember { mutableStateOf<String?>(message) }
    LaunchedEffect(message) { if (message != null) lastMessage = message }
    Box(modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
        ) {
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr(lastMessage.orEmpty()),
                fontSize = (DsTokens.fs14 * scale).sp,
                lineHeight = (22 * scale).sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xF20F1115))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
    }
}

/**
 * 自动朗读开关图标 —— 官方 2.9.0 同款 Lottie（raw/auto_play_off / auto_play_on）：
 * 切换瞬间播放一次动画并停在末帧（官方 MobileHeader 同款表现）。
 */
/**
 * 官方 Lottie 为 LottieLab 导出：描边无颜色（sc/sw 缺失，运行时由官方注入）。
 * 这里加载时把状态色写进每个 stroke，lottie-android 才能渲染出来。
 */
fun tintedLottieSpec(
    context: android.content.Context,
    rawRes: Int,
    color: Color,
): com.airbnb.lottie.compose.LottieCompositionSpec? {
    return try {
        val raw = context.resources.openRawResource(rawRes).bufferedReader().use { it.readText() }
        val obj = org.json.JSONObject(raw)
        // Lottie 标准键: 描边/填充颜色都在 "c"(归一化 RGBA 数组), 描边粗细在 "w"。
        // 旧版误写 sc/sw 被 lottie-android 忽略 → 动画永远烤死黑色。
        val rgba = org.json.JSONArray()
            .put(color.red.toDouble()).put(color.green.toDouble())
            .put(color.blue.toDouble()).put(1.0)
        fun paint(): org.json.JSONObject =
            org.json.JSONObject().put("a", 0).put("k", org.json.JSONArray(rgba.toString()))
        fun inject(node: Any?) {
            when (node) {
                is org.json.JSONObject -> {
                    when (node.optString("ty")) {
                        // 无条件覆盖: 官方导出自带黑色, 保留会混色; 填充(喇叭身/原子心)同样注入
                        // 只注入状态色: 官方静态矢量环厚 == Lottie 原生 w(1.4),
                        // 覆盖笔宽会破坏 ink 匹配(官方源码 rbc.u 同款只注色)
                        "st" -> node.put("c", paint())
                        "fl" -> node.put("c", paint())
                    }
                    node.keys().forEach { inject(node.opt(it)) }
                }
                is org.json.JSONArray -> for (i in 0 until node.length()) inject(node.opt(i))
            }
        }
        inject(obj)
        com.airbnb.lottie.compose.LottieCompositionSpec.JsonString(obj.toString())
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ReadAloudIcon(
    muted: Boolean,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    /** 朗读中：两条音波按 2→1→0→1→2 循环波动（官方顶栏播放态） */
    playing: Boolean = false,
) {
    // Web AutoReadAloudIcon 同款：两枚官方静态矢量(同 24 canvas、喇叭身同几何)交叉淡入淡出。
    // 不用 Lottie：auto_play 画布 25x24 与静态 24 不匹配会缩放跳变，且"入场播一次"
    // 会在退出通话/返回页面时从 ON 姿态起播，看起来像"关闭的朗读被打开"。
    val colors = LocalDeepSeekColors.current
    val ink = tint ?: colors.textPrimary
    if (playing && !muted) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "readAloudWaves")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 5f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    durationMillis = 1000,
                    easing = androidx.compose.animation.core.LinearEasing,
                ),
            ),
            label = "readAloudWavePhase",
        )
        // 2 → 1 → 0 → 1 → 2（每档 200ms）
        val count = when (phase.toInt().coerceIn(0, 4)) {
            0 -> 2
            1 -> 1
            2 -> 0
            3 -> 1
            else -> 2
        }
        Box(modifier.size(22.dp)) {
            Icon(
                painter = DsIcons.playBody,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.matchParentSize(),
            )
            if (count >= 1) {
                Icon(
                    painter = DsIcons.playWaveInner,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.matchParentSize(),
                )
            }
            if (count >= 2) {
                Icon(
                    painter = DsIcons.playWaveOuter,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        return
    }
    // 用户指定方向：关闭=斜线从左上到右下渐入；开启=从右下到左上淡出。
    // 用沿 x 轴扫掠的裁剪实现（斜线走向即左上→右下）：关闭 0→1 从左向右擦入，
    // 开启 1→0 从右向左擦除。官方静音矢量带留空槽，未揭示区仍是完整喇叭。
    val reveal by animateFloatAsState(
        targetValue = if (muted) 1f else 0f,
        animationSpec = tween(320),
        label = "readAloudReveal",
    )
    Box(modifier.size(22.dp)) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_off_play_media24),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.matchParentSize().clip(RevealComplement(reveal)),
        )
        if (reveal > 0.001f) {
            Icon(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_off_mute_audio24),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.matchParentSize().clip(RevealRect(reveal)),
            )
        }
    }
}

/** 揭示区补集（右侧剩余）：底图只留在未揭示区，静音矢量的留空槽保持真透明。 */
private class RevealComplement(val progress: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline = androidx.compose.ui.graphics.Outline.Rectangle(
        androidx.compose.ui.geometry.Rect(size.width * progress.coerceIn(0f, 1f), 0f, size.width, size.height)
    )
}

/** 从左到右的矩形揭示（progress 0..1）；用于朗读斜线沿自身方向的擦入/擦出。 */
private class RevealRect(val progress: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline = androidx.compose.ui.graphics.Outline.Rectangle(
        androidx.compose.ui.geometry.Rect(0f, 0f, size.width * progress.coerceIn(0f, 1f), size.height)
    )
}

/** 旧对角半平面（保留给其他裁剪使用）。 */
private class DiagHalfPlane(val c: Float, val keepGreater: Boolean) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val w = size.width
        val h = size.height
        val cc = c * w
        val poly = listOf(0f to 0f, w to 0f, w to h, 0f to h)
        val out = mutableListOf<Pair<Float, Float>>()
        fun inside(p: Pair<Float, Float>) =
            if (keepGreater) p.first + p.second >= cc else p.first + p.second <= cc
        for (i in poly.indices) {
            val cur = poly[i]
            val nxt = poly[(i + 1) % poly.size]
            val curIn = inside(cur)
            val nxtIn = inside(nxt)
            if (curIn) out.add(cur)
            if (curIn != nxtIn) {
                val t = (cc - cur.first - cur.second) /
                    ((nxt.first - cur.first) + (nxt.second - cur.second))
                out.add(
                    (cur.first + (nxt.first - cur.first) * t) to
                        (cur.second + (nxt.second - cur.second) * t),
                )
            }
        }
        val path = androidx.compose.ui.graphics.Path()
        if (out.size >= 3) {
            path.moveTo(out[0].first, out[0].second)
            for (pt in out.drop(1)) path.lineTo(pt.first, pt.second)
            path.close()
        }
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}

/**
 * 字体大小刻度滑杆（官方 FontSizeSlider/r17 同款）：
 * 轨道 2dp 灰(#B9BABB/深#7D7F85)、刻度 2×12 两端均布、把手 26dp 白圆 + 软阴影，
 * 拖动时把手 1.0→1.2× 放大；整体随图标比例缩放（官方 density 机制）。
 */
@Composable
fun DsScaleSlider(
    index: Int,
    count: Int,
    onIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val iconScale = io.github.citynanflower.deepseekchat.ui.LocalIconScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val trackColor = if (isDark) Color(0xFF7D7F85) else Color(0xFFB8B8B8)
    val densityFactor = LocalDensity.current.density
    fun density(dp: Float): Float = dp * densityFactor * iconScale
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    // 拖动中直接跟随；松手后 120ms 过渡
    var dragging by remember { mutableStateOf(false) }
    val animatedIndex by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = tween(60),
        label = "scale-handle",
    )
    val shown = if (dragging) index.toFloat() else animatedIndex
    // 官方 thumb：拖动 1.0→1.2× 弹性放大
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.2f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "thumb-scale",
    )

    // 复刻版：轨道/刻度两端内缩 14dp
    fun insetPx(width: Float): Float = 14f * densityFactor * iconScale
    fun indexAt(x: Float, width: Float): Int {
        if (width <= 0f || count <= 1) return 0
        val ins = insetPx(width)
        val usable = (width - 2 * ins).coerceAtLeast(1f)
        return ((x - ins) / usable * (count - 1)).toInt().coerceIn(0, count - 1)
    }

    Canvas(
        modifier
            .height(28.dp)
            .fillMaxWidth()
            .onSizeChanged { sizePx = it }
            .pointerInput(count) {
                detectTapGestures { offset ->
                    onIndexChange(indexAt(offset.x, size.width.toFloat()))
                }
            }
            .pointerInput(count) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    change.consume()
                    onIndexChange(indexAt(change.position.x, size.width.toFloat()))
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        // 轨道 2dp（官方 app 传入 height(2dp)）
        val ins = insetPx(w)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(ins, cy - density(1f)),
            size = androidx.compose.ui.geometry.Size((w - 2 * ins).coerceAtLeast(0f), density(2f)),
            cornerRadius = CornerRadius(density(1f)),
        )
        // 刻度 2×12，两端均布
        if (count > 1) {
            val tickW = density(2f)
            val tickH = density(10f)
            for (i in 0 until count) {
                val x = ins + (w - 2 * ins) * i / (count - 1).coerceAtLeast(1)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x - tickW / 2f, cy - tickH / 2f),
                    size = androidx.compose.ui.geometry.Size(tickW, tickH),
                    cornerRadius = CornerRadius(density(1f)),
                )
            }
        }
        // 把手 26dp 白圆（拖动放大 1.2×）；白底面板上靠多层软阴影显形（官方 ~7dp 投影）
        if (w > 0f && count > 1) {
            val hx = ins + (w - 2 * ins) * shown / (count - 1)
            val r = density(14f) * thumbScale
            val sy = cy + density(1f)
            drawCircle(color = Color(0x0A000000), radius = r + density(3f), center = Offset(hx, sy))
            drawCircle(color = Color(0x12000000), radius = r + density(2f), center = Offset(hx, sy))
            drawCircle(color = Color(0x1A000000), radius = r + density(1f), center = Offset(hx, sy))
            drawCircle(
                color = Color.White,
                radius = r,
                center = Offset(hx, cy),
            )
        }
    }
}

/**
 * 迷你滑杆（对齐 Web 温度 input[type=range] accent-color）：
 * 触摸区 20dp 高；轨道 4px 圆角、已选部分品牌蓝、拇指 12px 品牌圆。
 */
@Composable
fun DsMiniSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    var dragging by remember { mutableStateOf(false) }
    val animated by animateFloatAsState(
        targetValue = value,
        animationSpec = tween(120),
        label = "mini-handle",
    )
    val shown = if (dragging) value else animated
    fun fraction(v: Float): Float =
        ((v - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)

    Canvas(
        modifier
            .height(20.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .pointerInput(valueRange, enabled) {
                if (!enabled) return@pointerInput
                fun valueAt(x: Float, width: Float): Float {
                    if (width <= 0f) return valueRange.start
                    val f = (x / width).coerceIn(0f, 1f)
                    return valueRange.start + f * (valueRange.endInclusive - valueRange.start)
                }
                // 单手势循环同时处理点按与拖动：按下即跟手，拖动持续更新
                awaitEachGesture {
                    val down = awaitFirstDown()
                    dragging = true
                    onValueChange(valueAt(down.position.x, size.width.toFloat()))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        onValueChange(valueAt(change.position.x, size.width.toFloat()))
                        change.consume()
                    }
                    dragging = false
                }
            },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val trackH = 4.dp.toPx()
        val f = fraction(shown)
        // 未选中轨道
        drawRoundRect(
            color = colors.border,
            topLeft = Offset(0f, cy - trackH / 2f),
            size = androidx.compose.ui.geometry.Size(w, trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        // 已选部分（拇指钳制在轨道内，不压到数值）
        val thumbR = 6.dp.toPx()
        val hx = if (w > 2 * thumbR) thumbR + (w - 2 * thumbR) * f else w * f
        if (f > 0f) {
            drawRoundRect(
                color = colors.brand,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = androidx.compose.ui.geometry.Size(hx, trackH),
                cornerRadius = CornerRadius(trackH / 2f),
            )
        }
        // 拇指 12px 品牌圆 + 柔和描边
        drawCircle(
            color = Color.White,
            radius = thumbR + 1.dp.toPx(),
            center = Offset(hx, cy),
        )
        drawCircle(color = colors.brand, radius = thumbR, center = Offset(hx, cy))
    }
}

/** 全局无按压灰底（官方 chat/弹窗均无 ripple）。Dialog/Popup 新 composition 不继承父级 Local，需各自提供。 */
object NoIndication : androidx.compose.foundation.IndicationNodeFactory {
    override fun create(interactionSource: androidx.compose.foundation.interaction.InteractionSource): androidx.compose.ui.Modifier.Node =
        object : androidx.compose.ui.Modifier.Node() {}
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}
