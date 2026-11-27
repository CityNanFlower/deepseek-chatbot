import clsx from 'clsx'
import { useTranslate } from '../../i18n/index.js'
import { openContextManager } from '../settings/settingsDialogState.js'
import { analyzeSessionContext } from '../../context/budget.js'
import { CONTEXT_BUDGET_NAME_KEYS } from '../../context/labels.js'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import { formatMoney, usageCost } from '../../services/usagePricing.js'
import { formatCompactTokens, usageCacheRate } from '../../utils/tokens.js'
import { useCaveatHidden } from '../chatInput/caveatState.js'
import styles from './ContextStatusBar.module.css'

/**
 * 输入框下方的上下文状态小卡（上下文与记忆开启时）：
 * - 轮次 + 预算档位；
 * - 上下文占用 / 软上限；
 * - 上一轮缓存命中率（没有 usage 时显示占用百分比）。
 * 点击任意卡片打开上下文与记忆。
 */
export const ContextStatusBar = ({ sessionId }: { sessionId: string }) => {
  const t = useTranslate()
  const enabled = useSettings((state) => state.contextManagerEnabled)
  const contextBudget = useSettings((state) => state.contextBudget)
  const session = useChatStore((state) =>
    Object.hasOwn(state.sessionCache, sessionId) ? state.sessionCache[sessionId] : undefined
  )
  const caveatHidden = useCaveatHidden((state) => state.hidden)
  if (!enabled || !session) {
    return null
  }
  if (getVisibleMessages(session).length === 0) {
    return null
  }
  const usage = analyzeSessionContext(session, contextBudget)
  const lastReply = getVisibleMessages(session)
    .filter((message) => message.role === 'assistant')
    .at(-1)
  const lastUsage = lastReply?.usage
  const lastCost =
    lastUsage && lastReply ? usageCost(lastUsage, lastReply.model, lastReply.createdAt) : undefined
  return (
    <div className={clsx(styles.bar, caveatHidden && styles.hidden)}>
      <button type="button" className={styles.chip} onClick={() => openContextManager()}>
        {t('contextStatusRounds', {
          rounds: usage.plan.totalRounds,
          budget: t(CONTEXT_BUDGET_NAME_KEYS[contextBudget]),
        })}
      </button>
      <button type="button" className={styles.chip} onClick={() => openContextManager()}>
        {t('contextStatusTokens', {
          used: formatCompactTokens(usage.contentTokens),
          limit: formatCompactTokens(usage.softLimit),
        })}
      </button>
      <button
        type="button"
        className={styles.chip}
        title={lastUsage ? t('contextStatusCache', { rate: usageCacheRate(lastUsage) }) : undefined}
        onClick={() => openContextManager()}
      >
        {lastCost
          ? t('contextStatusCost', { amount: formatMoney(lastCost.total) })
          : t('contextStatusPercent', { percent: usage.percent })}
      </button>
    </div>
  )
}
