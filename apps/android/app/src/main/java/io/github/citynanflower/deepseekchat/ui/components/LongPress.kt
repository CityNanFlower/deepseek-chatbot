package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * 全链路统一的长按阈值（毫秒）：抽屉会话行、消息操作菜单、预设行共用。
 *
 * 之前会话行用「320ms 计时器 + combinedClickable 500ms 兜底」两套并存：
 * 到点弹菜单后用户松手，松手仍按 click 处理 → 打开会话/菜单被关掉，表现为唤出迟滞且不稳定。
 */
const val LONG_PRESS_MS = 320L

/**
 * 可靠长按：按下 [LONG_PRESS_MS] 后触发 [onLongPress]，并抑制松手时随后的 onClick。
 * `combinedClickable` 的 onLongClick 只作为极慢长按的兜底（两者都走 [onLongPress]，幂等）。
 */
@Composable
fun Modifier.longPressRow(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    // 本次按下周期里长按是否已触发：松手时的 onClick 必须被吞掉，避免「按住弹菜单→松手跳走」
    var fired by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, enabled) {
        if (!pressed) {
            fired = false
            return@LaunchedEffect
        }
        if (!enabled) return@LaunchedEffect
        delay(LONG_PRESS_MS)
        if (pressed) {
            fired = true
            onLongPress()
        }
    }
    return this.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
            if (fired) {
                fired = false
            } else {
                onClick()
            }
        },
        onLongClick = {
            if (enabled) {
                fired = true
                onLongPress()
            }
        },
    )
}