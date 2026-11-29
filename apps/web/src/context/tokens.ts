import type { AssistantMessage, Message, UserMessage } from '../services/chat/types.js'

/**
 * 上下文 token 估算（#5 v1）。
 *
 * 官方换算口径（docs/api.md §6.2）：1 个英文字符 ≈ 0.3 token，1 个中文字符 ≈ 0.6 token。
 * 这里按字符类别做近似，不做 BPE 分词：
 * - 服务端返回的 usage 才是准数，估算只用于发送前的预算裁剪与占用条；
 * - 图片按官方上限 1024 token/张保守计入；文档按文件大小粗估（解析后页数未知）；
 * - read_link 的 signature 解密后正文不在本地，按固定预留计入，避免低估。
 */

/** 中日韩文字（含扩展 A、假名、韩文）：0.6 token/字 */
const CJK_PATTERN = /[\u3040-\u30ff\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff\uac00-\ud7af]/u

/** 单条消息的协议开销（role 分隔、模板标记等） */
const MESSAGE_OVERHEAD = 4
/** 图片输入上限（docs/api.md §6.3：每张图最多 1024 token） */
export const IMAGE_TOKEN_ESTIMATE = 1024
/** read_link 签名恢复出的网页正文不在本地，按固定值预留 */
const READ_LINK_TOKEN_ESTIMATE = 1200
/** 每轮 latest_reminder 快照的估算 */
const REMINDER_OVERHEAD = 24

/** 文本 token 近似：中文 0.6/字，其他 0.3/字符 */
export const estimateTextTokens = (text: string): number => {
  if (!text) {
    return 0
  }
  let cjk = 0
  let other = 0
  for (const char of text) {
    if (CJK_PATTERN.test(char)) {
      cjk += 1
    } else {
      other += 1
    }
  }
  return Math.ceil(cjk * 0.6 + other * 0.3)
}

/** 文档附件按文件大小粗估；解析后的真实 token 以 usage 为准 */
const estimateDocumentTokens = (file: { size: number }): number =>
  Math.max(64, Math.min(32_000, Math.ceil(file.size / 4)))

const estimateFileTokens = (files: UserMessage['files'], includeImages: boolean): number =>
  files.reduce((total, file) => {
    if (file.isImage) {
      return includeImages ? total + IMAGE_TOKEN_ESTIMATE : total
    }
    return total + estimateDocumentTokens(file)
  }, 0)

/** 历史工具结果：搜索摘要按可见文本估，read_link 按固定预留 */
const estimateToolTokens = (reply: AssistantMessage): number => {
  let total = 0
  for (const block of reply.blocks) {
    if (block.type === 'server_tool_use') {
      total += estimateTextTokens(JSON.stringify(block.input)) + 8
    } else if (block.type === 'web_search_tool_result') {
      for (const item of block.content) {
        if (item.type === 'web_search_result') {
          total += estimateTextTokens(`${item.title}${item.snippet}${item.url}`) + 4
        }
      }
    } else if (block.type === 'web_fetch_tool_result') {
      total += block.kind === 'read_link' ? READ_LINK_TOKEN_ESTIMATE : 8
    }
  }
  return total
}

/** 用户消息正文（含协议开销） */
export const estimateUserTextTokens = (message: UserMessage): number =>
  MESSAGE_OVERHEAD + estimateTextTokens(message.content)

/** 附件：图片按视觉 token 估（无视觉模型不计），文档按解析文本长度粗估 */
export const estimateAttachmentTokens = (
  message: UserMessage,
  includeImages = true
): number => estimateFileTokens(message.files, includeImages)

/** 助手正文（含协议开销；不含工具结果与 latest_reminder） */
export const estimateAssistantTextTokens = (message: AssistantMessage): number => {
  let total = MESSAGE_OVERHEAD
  for (const block of message.blocks) {
    if (block.type === 'text') {
      total += estimateTextTokens(block.text)
    }
  }
  return total
}

/** 历史工具调用/结果 + latest_reminder（会随历史回传） */
export const estimateToolResultTokens = (message: AssistantMessage): number =>
  estimateToolTokens(message) +
  (message.latestReminder ? estimateTextTokens(message.latestReminder) + REMINDER_OVERHEAD : 0)

/** 助手消息正文 + 工具结果 + latest_reminder（历史思考不回传，不计） */
export const estimateAssistantTokens = (message: AssistantMessage): number =>
  estimateAssistantTextTokens(message) + estimateToolResultTokens(message)

/**
 * 单条消息进入请求时的估算。
 * 历史思考不回传（与 toAssistantParam 一致），因此不计入；续写前缀的思考由调用方单独加。
 */
export const estimateMessageTokens = (message: Message, includeImages = true): number =>
  message.role === 'user'
    ? estimateUserTextTokens(message) + estimateAttachmentTokens(message, includeImages)
    : estimateAssistantTokens(message)
