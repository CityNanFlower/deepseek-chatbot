import type { TranslationKey } from '../i18n/index.js'
import type { ContextBudgetId, ContextBudgetSetting } from './profiles.js'

export const CONTEXT_BUDGET_OPTIONS = [
  'conservative',
  'daily',
  'large',
  'xlarge',
] as const satisfies readonly ContextBudgetId[]

export const CONTEXT_BUDGET_NAME_KEYS: Record<ContextBudgetId, TranslationKey> = {
  conservative: 'contextManagerBudgetConservative',
  daily: 'contextManagerBudgetDaily',
  large: 'contextManagerBudgetLarge',
  xlarge: 'contextManagerBudgetXlarge',
}

export const CONTEXT_BUDGET_DESC_KEYS: Record<ContextBudgetId, TranslationKey> = {
  conservative: 'contextManagerBudgetConservativeDesc',
  daily: 'contextManagerBudgetDailyDesc',
  large: 'contextManagerBudgetLargeDesc',
  xlarge: 'contextManagerBudgetXlargeDesc',
}

/** 设置值显示名：跟随模式 / 自定义 / 固定档位 */
export const contextBudgetLabelKey = (setting: ContextBudgetSetting): TranslationKey =>
  setting === 'follow'
    ? 'contextManagerBudgetFollow'
    : setting === 'custom'
      ? 'contextManagerBudgetCustom'
      : CONTEXT_BUDGET_NAME_KEYS[setting]
