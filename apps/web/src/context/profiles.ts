/**
 * 上下文预算档位（decisions §6/§10.1）。
 * 用户可在「设置 → 开发者工具 → 上下文管理器」切换；默认日常档。
 */
export type ContextBudgetId = 'conservative' | 'daily' | 'large'

export type ContextLimits = {
  /** 软上限：超过后开始裁掉最旧轮次 */
  softLimit: number
  /** 建议整理上下文的阈值 */
  compressHint: number
  /** 最近保留轮次上限 */
  recentRounds: number
  /** 对话部分预算（L4） */
  dialogueBudget: number
  /** 输出预留（L5） */
  outputReserve: number
  /** 服务端上下文硬上限，仅用于越界提示 */
  hardLimit: number
}

export const CONTEXT_LIMITS: Record<ContextBudgetId, ContextLimits> = {
  // 保守：32K 软上限 / 10 轮，适合小上下文与成本敏感场景
  conservative: {
    softLimit: 32_000,
    compressHint: 24_000,
    recentRounds: 10,
    dialogueBudget: 12_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
  // 日常（默认）：64K / 20 轮，decisions §6 的默认值
  daily: {
    softLimit: 64_000,
    compressHint: 48_000,
    recentRounds: 20,
    dialogueBudget: 24_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
  // 大窗口：128K / 30 轮，适合长文档、长会话（输入 token 成本更高）
  large: {
    softLimit: 128_000,
    compressHint: 96_000,
    recentRounds: 30,
    dialogueBudget: 64_000,
    outputReserve: 8_000,
    hardLimit: 1_048_576,
  },
}

export const DEFAULT_CONTEXT_BUDGET: ContextBudgetId = 'daily'

export const isContextBudgetId = (value: unknown): value is ContextBudgetId =>
  value === 'conservative' || value === 'daily' || value === 'large'

export const getContextLimits = (id: ContextBudgetId): ContextLimits => CONTEXT_LIMITS[id]
