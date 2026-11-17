import type {
  ChatModel,
  CreateMessageRequest,
  DeepseekReadUrlTool,
  DeepseekWebSearchTool,
  MessageParam,
  ReasoningEffort,
} from './types.js'

/**
 * 请求组装的唯一入口（#3）：store 与组件不再手拼 CreateMessageRequest。
 * 入参是各模式解析出的请求要素，缺省字段按协议省略——
 * 省略 safety_check / title / tools 才能保留采样参数（官方会在声明这些字段时忽略采样）。
 */
export type MessageRequestConfig = {
  model: ChatModel
  system: string
  messages: MessageParam[]
  /** 深度思考开关 */
  thinking: boolean
  /** 思考档位；仅在思考开启时随请求发送 */
  effort?: ReasoningEffort
  /** 输出上限（含思考 token）；缺省 = 服务端默认 */
  maxTokens?: number
  /** 采样温度；仅非思考请求有效 */
  temperature?: number
  /** 服务端联网工具；空数组整体省略 */
  tools: (DeepseekWebSearchTool | DeepseekReadUrlTool)[]
  /** high 档基础风控；创作模式不传以保留采样参数 */
  safetyCheck: boolean
  /** 同流标题（仅每会话首轮；创作模式走独立标题请求） */
  title: boolean
}

export const buildMessageRequest = (config: MessageRequestConfig): CreateMessageRequest => ({
  model: config.model,
  system: config.system,
  messages: config.messages,
  thinking: { type: config.thinking ? 'enabled' : 'disabled' },
  ...(config.thinking && config.effort ? { output_config: { effort: config.effort } } : {}),
  ...(config.maxTokens ? { max_tokens: config.maxTokens } : {}),
  ...(config.temperature !== undefined && !config.thinking
    ? { temperature: config.temperature }
    : {}),
  ...(config.tools.length > 0 ? { tools: config.tools } : {}),
  ...(config.safetyCheck ? { safety_check: { level: 'high' } } : {}),
  ...(config.title ? { title: { enabled: true } } : {}),
})
