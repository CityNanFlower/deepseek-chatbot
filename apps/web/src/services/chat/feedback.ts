import { create } from 'zustand'

export type MessageFeedback = 'like' | 'dislike'

export type FeedbackRecord = {
  value: MessageFeedback
  /** 不喜欢的原因（用于后续请求的系统提示，真正影响回答） */
  reason?: string
  /** 记录所属会话，便于按会话累计原因 */
  sessionId?: string
  at: number
}

const STORAGE_KEY = 'chat-demo:message-feedback'

/** 兼容旧版（record 直接是 'like' | 'dislike' 字符串） */
const load = (): Record<string, FeedbackRecord> => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : {}
    if (!parsed || typeof parsed !== 'object') {
      return {}
    }
    const records: Record<string, FeedbackRecord> = {}
    for (const [id, value] of Object.entries(parsed as Record<string, unknown>)) {
      if (value === 'like' || value === 'dislike') {
        records[id] = { value, at: 0 }
      } else if (value && typeof value === 'object' && 'value' in value) {
        const record = value as FeedbackRecord
        if (record.value === 'like' || record.value === 'dislike') {
          records[id] = record
        }
      }
    }
    return records
  } catch {
    return {}
  }
}

/** 消息级喜欢 / 不喜欢：仅存本机，按消息 id 记录，导入历史后沿用同一 id */
export const useFeedback = create<{ ratings: Record<string, FeedbackRecord> }>(() => ({
  ratings: load(),
}))

const persist = (ratings: Record<string, FeedbackRecord>) => {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(ratings))
  } catch {
    // 存储不可用时评价仍在本页生效
  }
}

/** 再次点击同一评价取消，点击另一种评价切换；不喜欢可带原因并绑定会话 */
export const setFeedback = (
  messageId: string,
  value: MessageFeedback,
  extra: { reason?: string; sessionId?: string } = {}
) => {
  useFeedback.setState((state) => {
    const entries = Object.entries(state.ratings).filter(([id]) => id !== messageId)
    if (state.ratings[messageId]?.value !== value) {
      entries.push([
        messageId,
        {
          value,
          reason: value === 'dislike' ? extra.reason : undefined,
          sessionId: extra.sessionId,
          at: Date.now(),
        },
      ])
    }
    const ratings = Object.fromEntries(entries) as Record<string, FeedbackRecord>
    persist(ratings)
    return { ratings }
  })
}

/** 给某一轮不喜欢补充原因（先点踩、随后在面板里选择原因时使用） */
export const setDislikeReason = (
  messageId: string,
  sessionId: string | undefined,
  reason: string
) => {
  useFeedback.setState((state) => {
    const existing = state.ratings[messageId]
    if (!existing || existing.value !== 'dislike') {
      return state
    }
    const ratings = {
      ...state.ratings,
      [messageId]: { ...existing, reason, sessionId: existing.sessionId ?? sessionId },
    }
    persist(ratings)
    return { ratings }
  })
}

/** 当前会话累计的不喜欢原因（去重，最多 3 条），注入后续请求的 system 末尾 */
export const feedbackHints = (sessionId: string): string[] => {
  const reasons = new Set<string>()
  for (const record of Object.values(useFeedback.getState().ratings)) {
    if (record.value === 'dislike' && record.sessionId === sessionId && record.reason) {
      reasons.add(record.reason)
    }
  }
  return [...reasons].slice(0, 3)
}
