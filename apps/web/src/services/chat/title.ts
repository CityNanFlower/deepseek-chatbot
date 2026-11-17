import { streamMessage } from '../api/client.js'
import { buildMessageRequest } from '../api/request.js'

/**
 * 创作模式的会话标题（decisions §2）：title 与采样参数互斥，
 * 同流声明 title 会禁用温度等采样，因此创作模式不用同流标题，
 * 改在回答结束后另发一次低成本 flash 非思考请求。
 * 极速/专家模式仍走同流标题（免费、无需额外请求）。
 */
const TITLE_SYSTEM_PROMPT =
  '你为对话生成简短标题：使用与用户提问相同的语言，不超过 20 字，' +
  '直接输出标题本身，不要引号、句末标点或任何解释。' +
  'Generate a short conversation title in the same language as the question.'

const QUESTION_LIMIT = 300

/** 生成失败（网络、限流、中断）时返回 null，会话保持「新对话」标题，不影响回答 */
export const generateSessionTitle = async (
  apiKey: string,
  question: string,
  signal: AbortSignal
): Promise<string | null> => {
  const prompt = question.trim().slice(0, QUESTION_LIMIT)
  if (!prompt) {
    return null
  }
  const events = streamMessage(
    apiKey,
    buildMessageRequest({
      model: 'deepseek-flash',
      system: TITLE_SYSTEM_PROMPT,
      messages: [{ role: 'user', content: prompt }],
      thinking: false,
      maxTokens: 64,
      temperature: 1,
      tools: [],
      safetyCheck: false,
      title: false,
    }),
    signal
  )
  let text = ''
  for await (const event of events) {
    if (event.type === 'content_block_delta' && event.delta.type === 'text_delta') {
      text += event.delta.text
    }
  }
  const title = text
    .split('\n')[0]
    .trim()
    .replace(/^["'「『]+/, '')
    .replace(/["'」』]+$/, '')
    .trim()
  return title || null
}
