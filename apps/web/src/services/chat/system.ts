import { feedbackHints } from './feedback.js'
import { genreDirective } from './genres.js'
import type { Session } from './types.js'

/** 所有生成请求统一携带的助手身份说明 */
export const BASE_SYSTEM_PROMPT = '该助手为DeepSeek，由深度求索公司创造。'

/**
 * system 提示组装（唯一入口）：
 * - 基础身份（所有模式）；
 * - 创作模式：预设快照 + 体裁尾注；
 * - 长期记忆（#5）：整理出的摘要，作为 L2 注入，原始消息仍完整保留在本地。
 *   `includeMemory=false` 用于上下文与记忆关闭时恢复原始行为；
 * - 评价反馈：本会话累计「不喜欢」原因放在最末，引导后续回答规避同类问题。
 */
export const buildSystemPrompt = (
  session: Session | undefined,
  options: { includeMemory?: boolean } = {}
): string => {
  const parts = [BASE_SYSTEM_PROMPT]
  if (session?.modeId === 'create') {
    parts.push(session.preset?.system?.trim() ?? '', genreDirective(session.genreId))
  }
  const memory = options.includeMemory === false ? undefined : session?.memory?.trim()
  if (memory) {
    parts.push(`长期记忆（由此前对话整理，可能不完整，仅作参考）：\n${memory}`)
  }
  if (session) {
    const hints = feedbackHints(session.id)
    if (hints.length > 0) {
      parts.push(`用户此前对回答的不满：${hints.join('；')}。请在后续回答中避免同类问题。`)
    }
  }
  return parts.filter(Boolean).join('\n\n')
}
