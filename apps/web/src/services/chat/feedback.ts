import { create } from 'zustand'

export type MessageFeedback = 'like' | 'dislike'

const STORAGE_KEY = 'chat-demo:message-feedback'

const load = (): Record<string, MessageFeedback> => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : {}
    return parsed && typeof parsed === 'object' ? (parsed as Record<string, MessageFeedback>) : {}
  } catch {
    return {}
  }
}

/** 消息级喜欢 / 不喜欢：仅存本机，按消息 id 记录，导入历史后沿用同一 id */
export const useFeedback = create<{ ratings: Record<string, MessageFeedback> }>(() => ({
  ratings: load(),
}))

/** 再次点击同一评价取消，点击另一种评价切换 */
export const setFeedback = (messageId: string, value: MessageFeedback) => {
  useFeedback.setState((state) => {
    const entries = Object.entries(state.ratings).filter(([id]) => id !== messageId)
    if (state.ratings[messageId] !== value) {
      entries.push([messageId, value])
    }
    const ratings = Object.fromEntries(entries) as Record<string, MessageFeedback>
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(ratings))
    } catch {
      // 存储不可用时评价仍在本页生效
    }
    return { ratings }
  })
}
