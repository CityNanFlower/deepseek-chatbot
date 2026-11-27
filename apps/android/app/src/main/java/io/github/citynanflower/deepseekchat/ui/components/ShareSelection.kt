package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 分享选择状态：由 DeepSeekApp 持有（顶栏需要显示「已选 N 组 / 全选」），
 * ChatScreen 负责写入组列表、读取勾选并在消息上渲染。
 */
@Stable
class ShareSelectionController {
    var selecting by mutableStateOf(false)
    var selected by mutableStateOf<Set<String>>(emptySet())
    var groups by mutableStateOf<List<ShareGroup>>(emptyList())

    val allSelected: Boolean get() = groups.isNotEmpty() && selected.size == groups.size

    fun enter(preselected: Set<String>) {
        selecting = true
        selected = preselected
    }

    fun exit() {
        selecting = false
        selected = emptySet()
    }

    fun toggle(groupId: String) {
        selected = if (groupId in selected) selected - groupId else selected + groupId
    }

    fun toggleAll() {
        selected = if (allSelected) emptySet() else groups.map { it.id }.toSet()
    }
}
