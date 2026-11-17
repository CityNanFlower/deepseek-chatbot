import { getVisibleMessages } from './branches.js'
import { loadSession } from './db.js'
import { useChatStore } from './store.js'
import type { Message, SessionSummary } from './types.js'

export type SessionSearchHit = {
  sessionId: string
  sessionTitle: string
  messageId: string
  role: Message['role']
  snippet: string
  createdAt: number
}

const messageText = (message: Message): string =>
  message.role === 'user'
    ? message.content
    : message.blocks
        .map((block) => (block.type === 'text' && !block.isTemplate ? block.text : ''))
        .join('\n')

const makeSnippet = (text: string, index: number, length: number): string => {
  const start = Math.max(0, index - 24)
  const end = Math.min(text.length, index + length + 36)
  const body = text.slice(start, end).replace(/\s+/g, ' ')
  return `${start > 0 ? '…' : ''}${body}${end < text.length ? '…' : ''}`
}

/** 跨会话搜索消息内容，按会话列表顺序返回；每个会话只搜当前可见分支，每条消息取首个匹配。 */
export const searchSessionMessages = async (
  sessions: SessionSummary[],
  query: string,
  limit = 60
): Promise<SessionSearchHit[]> => {
  const needle = query.trim().toLowerCase()
  if (!needle) {
    return []
  }
  const perSession = await Promise.all(
    sessions.map(async (summary) => {
      try {
        const session =
          useChatStore.getState().sessionCache[summary.id] ?? (await loadSession(summary.id))
        if (!session) {
          return []
        }
        const hits: SessionSearchHit[] = []
        for (const message of getVisibleMessages(session)) {
          const text = messageText(message)
          const index = text.toLowerCase().indexOf(needle)
          if (index < 0) {
            continue
          }
          hits.push({
            sessionId: session.id,
            sessionTitle: session.title,
            messageId: message.id,
            role: message.role,
            snippet: makeSnippet(text, index, needle.length),
            createdAt: message.createdAt,
          })
        }
        return hits
      } catch {
        // 单个会话数据损坏（如旧导入文件）不应让整次搜索失败
        return []
      }
    })
  )
  return perSession.flat().slice(0, limit)
}
