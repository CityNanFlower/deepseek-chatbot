import { streamMessage } from '../services/api/client.js'
import { buildMessageRequest } from '../services/api/request.js'
import type { Message } from '../services/chat/types.js'
import { getReplyText } from '../services/chat/reply.js'
import { estimateTextTokens } from './tokens.js'

/**
 * 手动整理上下文（#5）：flash 非思考、max_tokens 2K 的摘要请求。
 * 只生成长期记忆文本；原始消息仍完整保留在 IndexedDB，可继续回看，
 * 摘要由调用方写入 session.memory 并随后续请求的系统提示注入。
 */

/** 摘要请求的输入上限（估算）；超出时取最近的对话，旧内容靠已有记忆承接 */
const TRANSCRIPT_TOKEN_BUDGET = 40_000
/** 单条摘要的输出上限（含少量思考余量；本请求关闭思考） */
const SUMMARY_MAX_TOKENS = 2048

const SUMMARY_SYSTEM = `你是对话摘要助手。请把用户提供的对话记录压缩成一段可长期使用的记忆，供后续对话继续使用。
要求：
1. 保留用户身份/偏好/长期目标、已确认的事实与决定、关键结论、未完成事项与约定；
2. 不要编造、不要评价、不要输出 Markdown 标题或列表符号之外的格式；
3. 用第三人称陈述，中文，控制在 800 字以内；
4. 若同时提供了「此前记忆」，请把新信息与旧记忆合并去重，输出更新后的完整记忆。`

const describeUser = (message: Extract<Message, { role: 'user' }>): string => {
  const files = message.files.map((file) => file.name).filter(Boolean)
  const content = message.content.trim()
  const attachment = files.length > 0 ? `［附件：${files.join('、')}］` : ''
  return `用户：${content}${content && attachment ? '\n' : ''}${attachment}`
}

const describeAssistant = (message: Extract<Message, { role: 'assistant' }>): string => {
  const text = getReplyText(message).trim()
  return text ? `助手：${text}` : ''
}

/** 由旧到新的对话文本；超预算时保留最近部分并在开头标注省略 */
const buildTranscript = (messages: Message[]): string => {
  const entries = messages
    .map((message) =>
      message.role === 'user' ? describeUser(message) : describeAssistant(message)
    )
    .filter(Boolean)
  const selected: string[] = []
  let tokens = 0
  for (let index = entries.length - 1; index >= 0; index -= 1) {
    const entry = entries[index]
    const cost = estimateTextTokens(entry)
    if (selected.length > 0 && tokens + cost > TRANSCRIPT_TOKEN_BUDGET) {
      selected.push('（更早的对话已省略，请结合此前记忆理解）')
      break
    }
    selected.push(entry)
    tokens += cost
  }
  return selected.reverse().join('\n\n')
}

/**
 * 生成长期记忆；调用方负责鉴权与错误提示。
 * @param messages 当前分支可见消息（旧→新）
 * @param previousMemory 已有摘要，用于增量合并
 */
export const summarizeContext = async (
  apiKey: string,
  messages: Message[],
  previousMemory: string | undefined,
  signal: AbortSignal
): Promise<string> => {
  const transcript = buildTranscript(messages)
  if (!transcript.trim()) {
    throw new Error('No conversation to summarize')
  }
  const content = [
    previousMemory?.trim() ? `此前记忆：\n${previousMemory.trim()}` : '',
    `对话记录：\n${transcript}`,
  ]
    .filter(Boolean)
    .join('\n\n')

  const events = streamMessage(
    apiKey,
    buildMessageRequest({
      model: 'deepseek-flash',
      system: SUMMARY_SYSTEM,
      messages: [{ role: 'user', content }],
      thinking: false,
      maxTokens: SUMMARY_MAX_TOKENS,
      // 关闭思考后采样参数有效；摘要需要稳定，用低温度
      temperature: 0.3,
      tools: [],
      safetyCheck: false,
      title: false,
    }),
    signal
  )
  let summary = ''
  for await (const event of events) {
    if (event.type === 'content_block_delta' && event.delta.type === 'text_delta') {
      summary += event.delta.text
    }
  }
  const text = summary.trim()
  if (!text) {
    throw new Error('Empty summary')
  }
  return text
}
