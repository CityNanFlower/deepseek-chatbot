package io.github.citynanflower.deepseekchat.data

import kotlinx.serialization.Serializable

/**
 * 本机「分享过的对话」记录：按会话去重，只保存最后一次分享的时间/形式/组数。
 * 不保存分享内容、图片或链接（本客户端没有链接分享）。
 */
@Serializable
data class SharedRecord(
    val sessionId: String,
    val title: String,
    val sharedAt: Long,
    /** image / markdown */
    val format: String,
    val groups: Int,
    /** 定位用：最后一组问答的用户消息 id（从分享记录跳回对话时滚到这条） */
    val anchorMessageId: String? = null,
    /** 摘录分享时保存被摘录的原文（用于跳回后定位/高亮；普通分享为 null） */
    val excerpt: String? = null,
)
