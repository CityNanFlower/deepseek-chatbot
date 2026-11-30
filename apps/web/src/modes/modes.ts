import type { TranslationKey } from '../i18n/index.js'
import type { ChatModel, ReasoningEffort } from '../services/api/types.js'

/**
 * 会话级模式（decisions §2/§5）：建会话时确定，会话中只读不可切换。
 * - chat（极速）：flash，思考与搜索随输入区开关，服务端联网工具；
 * - expert（专家）：v4-pro，思考可开关（开时 effort 默认 high），智能搜索走
 *   Anthropic 标准 web_search_20250305（max_uses=5）；
 * - create（创作）：思考强制关，带采样参数（因此不传 safety_check / title / tools），
 *   模型档位建会话时定（标准 flash / 强化 pro），标题另发独立请求。
 */
export type ModeId = 'chat' | 'expert' | 'create'

/** 创作模式的模型档位：标准 = flash，强化 = pro */
export type CreateModelTier = 'flash' | 'pro'

/**
 * 模式能力表（decisions §2）。字段即请求组装的事实来源：
 * - thinking：`toggle` 跟随输入区开关；`fixed-on` / `fixed-off` 强制；
 * - effort：思考开启时的 output_config.effort（Messages 协议为顶层字段，非 thinking.effort）；
 * - tools：声明给服务端的联网工具；chat 恒带 read_url，web_search 随智能搜索开关；
 * - safetyCheck：high 档基础风控；create 不传（声明后会禁用采样参数）；
 * - sameStreamTitle：同流标题仅首轮；create 不声明（title 会禁用采样参数），
 *   由独立的低成本标题请求补齐（services/chat/title.ts）；
 * - maxTokens：输出上限（含思考 token）；缺省 = 服务端默认（思考 65,536）；
 * - sampling：采样温度（0.85–1.0，decisions §2）；Messages 协议没有
 *   frequency/presence penalty，采样只在非思考模式生效。
 */
export type ModeProfile = {
  id: ModeId
  /** 界面短名（胶囊/设置用） */
  labelKey: TranslationKey
  /** 默认请求模型；create 按模型档位覆盖 */
  model: ChatModel
  thinking: 'toggle' | 'fixed-on' | 'fixed-off'
  effort: Extract<ReasoningEffort, 'high' | 'max'>
  tools: 'none' | 'url' | 'url+search' | 'standard-search'
  safetyCheck: boolean
  sameStreamTitle: boolean
  maxTokens?: number
  sampling?: { temperature: number }
}

export const MODE_PROFILES: Record<ModeId, ModeProfile> = {
  chat: {
    id: 'chat',
    labelKey: 'modeChatName',
    model: 'deepseek-flash',
    thinking: 'toggle',
    effort: 'high',
    tools: 'url+search',
    safetyCheck: true,
    sameStreamTitle: true,
  },
  expert: {
    id: 'expert',
    labelKey: 'modeExpertName',
    model: 'deepseek-v4-pro',
    thinking: 'toggle',
    effort: 'high',
    // pro 走 Anthropic 标准 web_search 服务端工具（Messages 通道直接可用）
    tools: 'standard-search',
    safetyCheck: true,
    // pro 不支持同流 title，改由回答后的独立 flash 请求补标题
    sameStreamTitle: false,
    maxTokens: 32768,
  },
  create: {
    id: 'create',
    labelKey: 'modeCreateName',
    model: 'deepseek-flash',
    thinking: 'fixed-off',
    effort: 'high',
    tools: 'none',
    safetyCheck: false,
    sameStreamTitle: false,
    maxTokens: 8192,
    sampling: { temperature: 1 },
  },
}

export const isModeId = (value: unknown): value is ModeId =>
  value === 'chat' || value === 'expert' || value === 'create'

export const isCreateModelTier = (value: unknown): value is CreateModelTier =>
  value === 'flash' || value === 'pro'

export const isChatModel = (value: unknown): value is ChatModel =>
  value === 'deepseek-flash' || value === 'deepseek-v4-pro'

/** 胶囊顺序（decisions §5）：专家（💎）左 / 极速（⚡）中 / 创作（✍）右 */
export const CAPSULE_MODE_ORDER: readonly ModeId[] = ['expert', 'chat', 'create']

/** 会话绑定模式的完整画像：create 按模型档位解析出最终模型 */
export const resolveSessionProfile = (
  modeId: ModeId,
  createModel: ChatModel = MODE_PROFILES.create.model
): ModeProfile => {
  const profile = MODE_PROFILES[modeId]
  if (modeId === 'create' && createModel !== profile.model) {
    return { ...profile, model: createModel }
  }
  return profile
}

/** 该模式是否提供智能搜索开关（flash 走扩展工具，pro 走标准工具） */
export const profileSupportsSearch = (profile: ModeProfile): boolean =>
  profile.tools === 'url+search' || profile.tools === 'standard-search'

/** 标准 web_search 的单次请求搜索次数上限（Anthropic 语义 max_uses） */
export const EXPERT_WEB_SEARCH_MAX_USES = 5

/** 该模型是否支持图片视觉输入（v4-pro 纯文本，decisions §2/§4） */
export const modelSupportsVision = (model: ChatModel): boolean => model === 'deepseek-flash'
