/**
 * 上下文预算档位（对齐 Android `context/Context.kt`）：
 * - 跟随模式（默认）：极速 128K，专家/创作 256K；
 * - 固定档位：保守 32K / 日常 64K / 大窗口 128K / 超大窗口 256K；
 * - 自定义：16K–512K，软上限由用户滑杆决定。
 * 已去掉轮数上限，只按 token 预算裁掉最旧整轮。
 */
export type ContextBudgetId = 'conservative' | 'daily' | 'large' | 'xlarge'

export type ContextBudgetSetting = ContextBudgetId | 'follow' | 'custom'

export type ContextLimits = {
  /** 软上限：超过后开始裁掉最旧轮次 */
  softLimit: number
  /** 建议整理上下文的阈值 */
  compressHint: number
  /** 对话部分预算（L4） */
  dialogueBudget: number
  /** 附件（图片/文档）单独预算：不挤占对话文本预算 */
  attachmentsBudget: number
  /** 输出预留（L5） */
  outputReserve: number
  /** 服务端上下文硬上限，仅用于越界提示 */
  hardLimit: number
}

export const CONTEXT_LIMITS: Record<ContextBudgetId, ContextLimits> = {
  conservative: {
    softLimit: 32_000,
    compressHint: 24_000,
    dialogueBudget: 12_000,
    attachmentsBudget: 16_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
  daily: {
    softLimit: 64_000,
    compressHint: 48_000,
    dialogueBudget: 24_000,
    attachmentsBudget: 16_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
  large: {
    softLimit: 128_000,
    compressHint: 96_000,
    dialogueBudget: 64_000,
    attachmentsBudget: 32_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
  xlarge: {
    softLimit: 256_000,
    compressHint: 192_000,
    dialogueBudget: 128_000,
    attachmentsBudget: 32_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
}

/** 自定义档默认值（K tokens），与 Android 一致。 */
export const DEFAULT_CONTEXT_BUDGET_CUSTOM_K = 128
/** 设置默认值：跟随模式。 */
export const DEFAULT_CONTEXT_BUDGET_SETTING: ContextBudgetSetting = 'follow'

export const isContextBudgetId = (value: unknown): value is ContextBudgetId =>
  value === 'conservative' || value === 'daily' || value === 'large' || value === 'xlarge'

export const isContextBudgetSetting = (value: unknown): value is ContextBudgetSetting =>
  value === 'follow' || value === 'custom' || isContextBudgetId(value)

export const getContextLimits = (id: ContextBudgetId): ContextLimits => CONTEXT_LIMITS[id]

/** 自定义预算：软上限 = K×1000，整理线 3/4，对话预算一半，附件 16K。 */
export const customLimits = (kTokens: number): ContextLimits => {
  const softLimit = Math.min(512, Math.max(16, kTokens)) * 1_000
  return {
    softLimit,
    compressHint: Math.floor(softLimit * 0.75),
    dialogueBudget: Math.floor(softLimit / 2),
    attachmentsBudget: 16_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  }
}

/** 跟随模式：极速 128K，专家/创作 256K；固定档返回自身；自定义仅用于文案（限制走 customLimits）。 */
export const resolveContextBudget = (
  setting: ContextBudgetSetting,
  modeId?: string
): ContextBudgetId => {
  if (setting === 'custom') {
    return 'daily'
  }
  if (setting === 'follow') {
    return modeId === 'chat' || modeId === undefined ? 'large' : 'xlarge'
  }
  return setting
}

export const limitsForBudget = (
  setting: ContextBudgetSetting,
  modeId?: string,
  customK: number = DEFAULT_CONTEXT_BUDGET_CUSTOM_K
): ContextLimits =>
  setting === 'custom' ? customLimits(customK) : getContextLimits(resolveContextBudget(setting, modeId))
