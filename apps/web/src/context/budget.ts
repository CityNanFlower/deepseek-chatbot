import { modelSupportsVision, resolveSessionProfile } from '../modes/modes.js'
import type { ChatModel } from '../services/api/types.js'
import { getVisibleMessages } from '../services/chat/branches.js'
import { getContextRounds } from '../services/chat/reply.js'
import { buildSystemPrompt } from '../services/chat/system.js'
import type { AssistantMessage, Message, Session, UserMessage } from '../services/chat/types.js'
import {
  DEFAULT_CONTEXT_BUDGET,
  getContextLimits,
  type ContextBudgetId,
  type ContextLimits,
} from './profiles.js'
import { estimateMessageTokens, estimateTextTokens } from './tokens.js'

/**
 * 上下文预算（#5，默认日常档）：
 * - 预算档位见 `context/profiles.ts`（保守 32K/10 轮、日常 64K/20 轮、大窗口 128K/30 轮）；
 * - 超出时只裁掉最旧的整轮，绝不拆轮；
 * - 硬上限 1,048,576（服务端上下文窗口）；超限仍由 400 预检兜底，不静默截断。
 */

export type ContextRound = [UserMessage, AssistantMessage]

export type ContextPlan = {
  /** 实际进入请求的轮次（旧→新） */
  rounds: ContextRound[]
  totalRounds: number
  includedRounds: number
  droppedRounds: number
  /** 入选轮次的估算 token（不含 system / 输出预留） */
  includedTokens: number
  /** 历史全部轮次的估算 token */
  totalTokens: number
  atRoundLimit: boolean
  atTokenLimit: boolean
}

export type ContextPlanOptions = {
  maxRounds?: number
  /** 对话部分的 token 预算 */
  dialogueBudget?: number
  includeImages?: boolean
}

export const estimateRoundTokens = ([user, reply]: ContextRound, includeImages: boolean): number =>
  estimateMessageTokens(user, includeImages) + estimateMessageTokens(reply, includeImages)

/**
 * 从最新一轮往前选，直到轮数或 token 预算用尽；至少保留最新一轮完整内容。
 * 轮次必须连续：遇到放不下的旧轮就停止，不会跳过它去取更早的轮次。
 */
export const selectContextRounds = (
  rounds: ContextRound[],
  options: ContextPlanOptions = {}
): ContextPlan => {
  const defaults = getContextLimits(DEFAULT_CONTEXT_BUDGET)
  const maxRounds = options.maxRounds ?? defaults.recentRounds
  const dialogueBudget = options.dialogueBudget ?? defaults.dialogueBudget
  const includeImages = options.includeImages ?? true
  const selected: ContextRound[] = []
  let includedTokens = 0
  let atTokenLimit = false
  for (let index = rounds.length - 1; index >= 0 && selected.length < maxRounds; index -= 1) {
    const round = rounds[index]
    const cost = estimateRoundTokens(round, includeImages)
    if (selected.length > 0 && includedTokens + cost > dialogueBudget) {
      atTokenLimit = true
      break
    }
    selected.push(round)
    includedTokens += cost
  }
  selected.reverse()
  return {
    rounds: selected,
    totalRounds: rounds.length,
    includedRounds: selected.length,
    droppedRounds: rounds.length - selected.length,
    includedTokens,
    totalTokens: rounds.reduce(
      (total, round) => total + estimateRoundTokens(round, includeImages),
      0
    ),
    atRoundLimit: rounds.length > maxRounds,
    atTokenLimit,
  }
}

export type ContextUsage = {
  budgetId: ContextBudgetId
  limits: ContextLimits
  plan: ContextPlan
  /** system（含预设/体裁/长期记忆）的估算 */
  systemTokens: number
  /** 长期记忆部分的估算（已包含在 systemTokens 内） */
  memoryTokens: number
  outputReserve: number
  /** system + 入选对话（不含输出预留），用于界面展示「已用上下文」 */
  contentTokens: number
  /** system + 入选对话 + 输出预留 */
  estimatedTotal: number
  softLimit: number
  percent: number
  shouldCompact: boolean
  overSoftLimit: boolean
  /** 服务端返回的上一轮实际用量（输入含缓存） */
  lastUsage: {
    input: number
    cached: number
    output: number
    total: number
  } | null
}

/** 发送前可用的对话预算：按 system 实际大小从软上限里扣，且不超过档位对话预算 */
export const dialogueBudgetFor = (systemTokens: number, limits: ContextLimits): number =>
  Math.min(
    limits.dialogueBudget,
    Math.max(8_000, limits.softLimit - limits.outputReserve - systemTokens)
  )

/** 当前会话的预算分析，供上下文管理器 UI 展示；发送时按同一套规则裁剪 */
export const analyzeSessionContext = (
  session: Session,
  budgetId: ContextBudgetId = DEFAULT_CONTEXT_BUDGET
): ContextUsage => {
  const limits = getContextLimits(budgetId)
  const visible = getVisibleMessages(session)
  const profile = resolveSessionProfile(session.modeId ?? 'chat', session.createModel)
  const includeImages = modelSupportsVision(profile.model)
  const system = buildSystemPrompt(session)
  const systemTokens = estimateTextTokens(system)
  const rounds = getContextRounds(visible)
  const plan = selectContextRounds(rounds, {
    maxRounds: limits.recentRounds,
    dialogueBudget: dialogueBudgetFor(systemTokens, limits),
    includeImages,
  })
  const memoryTokens = session.memory ? estimateTextTokens(session.memory) : 0
  const outputReserve = limits.outputReserve
  const contentTokens = systemTokens + plan.includedTokens
  const estimatedTotal = contentTokens + outputReserve
  const lastReply = visible
    .filter((message): message is AssistantMessage => message.role === 'assistant')
    .at(-1)
  const usage = lastReply?.usage
  return {
    budgetId,
    limits,
    plan,
    systemTokens,
    memoryTokens,
    outputReserve,
    contentTokens,
    estimatedTotal,
    softLimit: limits.softLimit,
    // 占用条只展示实际内容（输出预留单独用文字说明），避免空会话也显示固定占比
    percent: Math.min(
      100,
      Math.round((contentTokens / (limits.softLimit - limits.outputReserve)) * 100)
    ),
    shouldCompact: estimatedTotal >= limits.compressHint,
    overSoftLimit: estimatedTotal > limits.softLimit,
    lastUsage: usage
      ? {
          input:
            usage.input_tokens + usage.cache_creation_input_tokens + usage.cache_read_input_tokens,
          cached: usage.cache_read_input_tokens,
          output: usage.output_tokens,
          total:
            usage.input_tokens +
            usage.cache_creation_input_tokens +
            usage.cache_read_input_tokens +
            usage.output_tokens,
        }
      : null,
  }
}

/** 请求组装用：按会话模型能力、system 大小与用户预算档位裁剪历史 */
export const planRequestContext = (
  history: Message[],
  options: { system: string; model: ChatModel; budgetId: ContextBudgetId }
): ContextPlan => {
  const limits = getContextLimits(options.budgetId)
  return selectContextRounds(getContextRounds(history), {
    maxRounds: limits.recentRounds,
    dialogueBudget: dialogueBudgetFor(estimateTextTokens(options.system), limits),
    includeImages: modelSupportsVision(options.model),
  })
}
