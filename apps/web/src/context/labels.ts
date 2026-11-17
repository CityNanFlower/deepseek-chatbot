import type { TranslationKey } from '../i18n/index.js'
import type { ContextBudgetId } from './profiles.js'

export const CONTEXT_BUDGET_OPTIONS = ['conservative', 'daily', 'large'] as const

export const CONTEXT_BUDGET_NAME_KEYS: Record<ContextBudgetId, TranslationKey> = {
  conservative: 'contextManagerBudgetConservative',
  daily: 'contextManagerBudgetDaily',
  large: 'contextManagerBudgetLarge',
}

export const CONTEXT_BUDGET_DESC_KEYS: Record<ContextBudgetId, TranslationKey> = {
  conservative: 'contextManagerBudgetConservativeDesc',
  daily: 'contextManagerBudgetDailyDesc',
  large: 'contextManagerBudgetLargeDesc',
}
