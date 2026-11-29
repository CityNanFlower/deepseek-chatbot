import { modelSupportsVision, resolveSessionProfile } from '../modes/modes.js'
import type { ChatModel } from '../services/api/types.js'
import { getVisibleMessages } from '../services/chat/branches.js'
import { getContextRounds } from '../services/chat/reply.js'
import { buildSystemPrompt } from '../services/chat/system.js'
import type { AssistantMessage, Message, Session, UserMessage } from '../services/chat/types.js'
import {
  DEFAULT_CONTEXT_BUDGET_CUSTOM_K,
  getContextLimits,
  limitsForBudget,
  resolveContextBudget,
  type ContextBudgetId,
  type ContextBudgetSetting,
  type ContextLimits,
} from './profiles.js'
import {
  estimateAssistantTextTokens,
  estimateAssistantTokens,
  estimateAttachmentTokens,
  estimateMessageTokens,
  estimateTextTokens,
  estimateToolResultTokens,
  estimateUserTextTokens,
} from './tokens.js'

/**
 * 上下文预算（对齐 Android）：
 * - 默认跟随模式：极速 128K、专家/创作 256K；也可固定 32/64/128/256K 或自定义 16–512K；
 * - 只按 token 预算裁掉最旧的整轮，绝不拆轮；不再限制轮数；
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
  atTokenLimit: boolean
}

export type ContextPlanOptions = {
  /** 对话部分的 token 预算 */
  dialogueBudget?: number
  /** 附件（图片/文档）的独立预算 */
  attachmentsBudget?: number
  includeImages?: boolean
}

export const estimateRoundTokens = ([user, reply]: ContextRound, includeImages: boolean): number =>
  estimateMessageTokens(user, includeImages) + estimateMessageTokens(reply, includeImages)

/** 轮次 token 拆分：第一项 = 文本/工具结果（对话预算管），第二项 = 附件（附件预算管） */
export const estimateRoundSplitTokens = (
  [user, reply]: ContextRound,
  includeImages: boolean
): [number, number] => [
  estimateUserTextTokens(user) + estimateAssistantTokens(reply),
  estimateAttachmentTokens(user, includeImages),
]

/**
 * 从最新一轮往前选，直到 token 预算用尽；至少保留最新一轮完整内容。
 * 轮次必须连续：遇到放不下的旧轮就停止，不会跳过它去取更早的轮次。
 */
export const selectContextRounds = (
  rounds: ContextRound[],
  options: ContextPlanOptions = {}
): ContextPlan => {
  const defaults = getContextLimits('daily')
  const dialogueBudget = options.dialogueBudget ?? defaults.dialogueBudget
  const attachmentsBudget = options.attachmentsBudget ?? defaults.attachmentsBudget
  const includeImages = options.includeImages ?? true
  const selected: ContextRound[] = []
  let includedTokens = 0
  let includedAttachments = 0
  let atTokenLimit = false
  for (let index = rounds.length - 1; index >= 0; index -= 1) {
    const round = rounds[index]
    const [textCost, attachmentCost] = estimateRoundSplitTokens(round, includeImages)
    // 双预算：文本/工具结果吃对话预算，图片/文档吃附件预算——附件不再挤占对话轮次
    const textFull = selected.length > 0 && includedTokens + textCost > dialogueBudget
    const attachmentsFull =
      selected.length > 0 && includedAttachments + attachmentCost > attachmentsBudget
    if (textFull || attachmentsFull) {
      atTokenLimit = true
      break
    }
    selected.push(round)
    includedTokens += textCost
    includedAttachments += attachmentCost
  }
  selected.reverse()
  return {
    rounds: selected,
    totalRounds: rounds.length,
    includedRounds: selected.length,
    droppedRounds: rounds.length - selected.length,
    includedTokens: includedTokens + includedAttachments,
    totalTokens: rounds.reduce(
      (total, round) => total + estimateRoundTokens(round, includeImages),
      0
    ),
    atTokenLimit,
  }
}

export type ContextBreakdown = {
  /** system 中除长期记忆外的部分 */
  systemPrompt: number
  memory: number
  /** 服务端注入的工具定义估算 */
  tools: number
  userMessages: number
  attachments: number
  assistantMessages: number
  toolResults: number
  outputReserve: number
}

/** 当前分支服务端实测的累计用量（只统计已结束回答的 usage） */
export type CumulativeUsage = {
  input: number
  cached: number
  output: number
  total: number
  /** 缓存命中率（0–100 整数） */
  cacheRate: number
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
  /** 本分支已完成回答的平均输出速度（纯生成耗时，未完成的不计） */
  averageTokensPerSecond: number | null
  /** 上下文构成分类（UI 彩条/图例） */
  breakdown: ContextBreakdown
  /** 本分支累计实测用量 */
  cumulativeUsage: CumulativeUsage
}

/** 发送前可用的对话预算：按 system 实际大小从软上限里扣，且不超过档位对话预算 */
export const dialogueBudgetFor = (systemTokens: number, limits: ContextLimits): number =>
  Math.min(
    limits.dialogueBudget,
    Math.max(8_000, limits.softLimit - limits.outputReserve - systemTokens)
  )

/** 当前会话的预算分析，供上下文与记忆 UI 展示；发送时按同一套规则裁剪 */
export const analyzeSessionContext = (
  session: Session,
  budgetSetting: ContextBudgetSetting = 'follow',
  customK: number = DEFAULT_CONTEXT_BUDGET_CUSTOM_K
): ContextUsage => {
  const budgetId = resolveContextBudget(budgetSetting, session.modeId)
  const limits = limitsForBudget(budgetSetting, session.modeId, customK)
  const visible = getVisibleMessages(session)
  const profile = resolveSessionProfile(session.modeId ?? 'chat', session.createModel)
  const includeImages = modelSupportsVision(profile.model)
  const system = buildSystemPrompt(session)
  const systemTokens = estimateTextTokens(system)
  const rounds = getContextRounds(visible)
  const plan = selectContextRounds(rounds, {
    dialogueBudget: dialogueBudgetFor(systemTokens, limits),
    attachmentsBudget: limits.attachmentsBudget,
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
  // 上下文构成分类：system / 记忆 / 工具定义 / 用户 / 附件 / 助手 / 工具结果 / 输出预留
  const breakdown: ContextBreakdown = {
    systemPrompt: Math.max(0, systemTokens - memoryTokens),
    memory: memoryTokens,
    tools: profile.tools === 'none' ? 0 : 1_000,
    userMessages: plan.rounds.reduce(
      (total, [user]) => total + estimateUserTextTokens(user),
      0
    ),
    attachments: plan.rounds.reduce(
      (total, [user]) => total + estimateAttachmentTokens(user, includeImages),
      0
    ),
    assistantMessages: plan.rounds.reduce(
      (total, [, reply]) => total + estimateAssistantTextTokens(reply),
      0
    ),
    toolResults: plan.rounds.reduce(
      (total, [, reply]) => total + estimateToolResultTokens(reply),
      0
    ),
    outputReserve,
  }
  // 累计消耗：只统计服务端返回过 usage 的回答（输入含未命中/缓存创建/缓存命中）
  let cumulativeInput = 0
  let cumulativeCached = 0
  let cumulativeOutput = 0
  for (const message of visible) {
    if (message.role !== 'assistant' || !message.usage) {
      continue
    }
    cumulativeInput +=
      message.usage.input_tokens +
      message.usage.cache_creation_input_tokens +
      message.usage.cache_read_input_tokens
    cumulativeCached += message.usage.cache_read_input_tokens
    cumulativeOutput += message.usage.output_tokens
  }
  const cumulativeUsage: CumulativeUsage = {
    input: cumulativeInput,
    cached: cumulativeCached,
    output: cumulativeOutput,
    total: cumulativeInput + cumulativeOutput,
    cacheRate: cumulativeInput > 0 ? Math.round((cumulativeCached / cumulativeInput) * 100) : 0,
  }
  // 只统计已结束的回答：流式中不更新，数字在每轮结束后才变化。
  // 分母用纯生成耗时（首个输出增量→流结束，相邻增量间隔 ≤2s 累计），旧消息没有计时则跳过。
  let timedOutput = 0
  let timedMillis = 0
  for (const message of visible) {
    if (
      message.role !== 'assistant' ||
      message.status === 'streaming' ||
      !message.usage ||
      !message.netGenMillis
    ) {
      continue
    }
    timedOutput += message.usage.output_tokens
    timedMillis += message.netGenMillis
  }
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
    averageTokensPerSecond:
      timedMillis > 0 ? Math.round((timedOutput * 1000) / timedMillis) : null,
    breakdown,
    cumulativeUsage,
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
  options: {
    system: string
    model: ChatModel
    budgetSetting: ContextBudgetSetting
    /** 用于跟随模式解析极速/专家档位 */
    modeId?: string
    customK?: number
  }
): ContextPlan => {
  const limits = limitsForBudget(options.budgetSetting, options.modeId, options.customK)
  return selectContextRounds(getContextRounds(history), {
    dialogueBudget: dialogueBudgetFor(estimateTextTokens(options.system), limits),
    attachmentsBudget: limits.attachmentsBudget,
    includeImages: modelSupportsVision(options.model),
  })
}
