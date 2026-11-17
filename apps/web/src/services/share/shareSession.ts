import { downloadBlob } from '../../utils/download.js'
import {
  recordShare,
  renderConversationCard,
  renderShareCard,
  type ShareEntry,
  type ShareRound,
} from './shareCard.js'

export type ShareResult = 'shared' | 'saved' | 'cancelled' | 'failed' | 'markdown'

const deliver = async (entry: Omit<ShareEntry, 'id' | 'at'>): Promise<ShareResult> => {
  try {
    const blob = await renderShareCard(entry)
    const file = new File([blob], `deepseek-chat-${Date.now()}.png`, { type: 'image/png' })
    if (navigator.canShare?.({ files: [file] })) {
      try {
        await navigator.share({ files: [file], title: entry.title })
        recordShare(entry)
        return 'shared'
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
          return 'cancelled'
        }
        // 系统分享失败时退回下载，保证卡片仍能拿到
      }
    }
    downloadBlob(file.name, blob)
    recordShare(entry)
    return 'saved'
  } catch {
    return 'failed'
  }
}

/** 分享当前会话：取当前分支最后一条回答的文本做摘要 */
const buildMarkdown = (title: string, rounds: ShareRound[]) => {
  const body = rounds
    .map((round) => `${round.role === 'user' ? '**用户**' : '**DeepSeek**'}：${round.text}`)
    .join('\n\n')
  return `# ${title}\n\n${body}\n\n---\n\n内容由 AI 生成，请仔细甄别。\n`
}

export type ShareMode = 'save' | 'wechat' | 'more'

/**
 * 分享勾选的若干轮对话：生成图片直接下载；分享到微信走系统分享（不支持时存图提示去微信发）；
 * 更多分享优先系统分享图片，否则导出 Markdown。
 */
export const shareRounds = async (
  sessionId: string,
  title: string,
  rounds: ShareRound[],
  mode: ShareMode,
  lastMessageId?: string
): Promise<ShareResult> => {
  try {
    const blob = await renderConversationCard({ title, rounds })
    const file = new File([blob], `deepseek-chat-${Date.now()}.png`, { type: 'image/png' })
    const excerpt = rounds.find((round) => round.role === 'assistant')?.text ?? ''
    if (mode !== 'save' && navigator.canShare?.({ files: [file] })) {
      try {
        await navigator.share({ files: [file], title })
        recordShare({ sessionId, title, excerpt, lastMessageId })
        return 'shared'
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
          return 'cancelled'
        }
        // 系统分享失败时退回本地文件，保证内容仍能拿到
      }
    }
    if (mode === 'more') {
      downloadBlob(
        `deepseek-chat-${Date.now()}.md`,
        new Blob([buildMarkdown(title, rounds)], { type: 'text/markdown' })
      )
      return 'markdown'
    }
    downloadBlob(file.name, blob)
    recordShare({ sessionId, title, excerpt, lastMessageId })
    return 'saved'
  } catch {
    return 'failed'
  }
}

/** 数据管理里对已有记录再次分享 */
export const reshare = (entry: ShareEntry): Promise<ShareResult> =>
  deliver({
    sessionId: entry.sessionId,
    title: entry.title,
    excerpt: entry.excerpt,
    lastMessageId: entry.lastMessageId,
  })

/** 复制卡片图片到剪贴板；不支持或失败时返回 false 由界面提示 */
export const copyShareCard = async (entry: ShareEntry): Promise<boolean> => {
  try {
    const blob = await renderShareCard(entry)
    await navigator.clipboard.write([new ClipboardItem({ 'image/png': blob })])
    return true
  } catch {
    return false
  }
}
