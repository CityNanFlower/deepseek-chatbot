import { loadFile, loadSession, loadSessionSummaries } from './db.js'

export type RecentImage = {
  id: string
  name: string
  blob: Blob
}

/**
 * 最近发送过的图片原件：会话按更新时间从新到旧、消息从后往前扫描，按附件 id 去重。
 * 只读本地存储，不发起请求；没有原件的附件跳过。
 */
export const listRecentImages = async (limit: number): Promise<RecentImage[]> => {
  const summaries = (await loadSessionSummaries()).sort((a, b) => b.updatedAt - a.updatedAt)
  const seen = new Set<string>()
  const images: RecentImage[] = []
  for (const summary of summaries) {
    const session = await loadSession(summary.id)
    if (!session) {
      continue
    }
    for (let i = session.messages.length - 1; i >= 0; i -= 1) {
      const message = session.messages[i]
      if (message.role !== 'user') {
        continue
      }
      for (let j = message.files.length - 1; j >= 0; j -= 1) {
        const file = message.files[j]
        if (!file.isImage || seen.has(file.id)) {
          continue
        }
        seen.add(file.id)
        const blob = await loadFile(file.id)
        if (blob) {
          images.push({ id: file.id, name: file.name, blob })
          if (images.length >= limit) {
            return images
          }
        }
      }
    }
  }
  return images
}
