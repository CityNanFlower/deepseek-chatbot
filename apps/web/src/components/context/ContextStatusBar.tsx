import clsx from 'clsx'
import { useTranslate } from '../../i18n/index.js'
import { openContextManager } from '../settings/settingsDialogState.js'
import { analyzeSessionContext } from '../../context/budget.js'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import { formatMoney, sessionCost } from '../../services/usagePricing.js'
import { formatCompactTokens, usageCacheRate } from '../../utils/tokens.js'
import {
  IconChatOutline16,
  IconCostOutline16,
  IconLayersOutline16,
  IconQuotaOutline16,
} from '../base/icons.js'
import { useCaveatHidden } from '../chatInput/caveatState.js'
import styles from './ContextStatusBar.module.css'

/**
 * 输入框下方的上下文状态卡（对齐 App）：
 * - 会话统计（轮数 + TPS）
 * - token 用量（累计 token + 缓存命中）
 * - 上下文（占用百分比 + 估算 token）
 * - 费用（本会话累计）
 * 点击任意卡片打开上下文与记忆。
 */
export const ContextStatusBar = ({ sessionId }: { sessionId: string }) => {
  const t = useTranslate()
  const enabled = useSettings((state) => state.contextManagerEnabled)
  const contextBudget = useSettings((state) => state.contextBudget)
  const customK = useSettings((state) => state.contextBudgetCustomK)
  const session = useChatStore((state) =>
    Object.hasOwn(state.sessionCache, sessionId) ? state.sessionCache[sessionId] : undefined
  )
  const caveatHidden = useCaveatHidden((state) => state.hidden)
  if (!enabled || !session) {
    return null
  }
  const visible = getVisibleMessages(session)
  if (visible.length === 0) {
    return null
  }
  const usage = analyzeSessionContext(session, contextBudget, customK)
  const cumulative = usage.cumulativeUsage
  const cumulativeCost = sessionCost(visible)
  const lastReply = visible
    .filter((message) => message.role === 'assistant')
    .at(-1)
  const lastUsage = lastReply?.usage
  const cards = [
    {
      key: 'sessions',
      icon: <IconChatOutline16 />,
      title: t('contextStatusSessions'),
      value: t('contextStatusSessionsValue', {
        rounds: usage.plan.totalRounds,
        tps: usage.averageTokensPerSecond ?? '—',
      }),
    },
    {
      key: 'tokens',
      icon: <IconQuotaOutline16 />,
      title: t('contextStatusTokensLabel'),
      value: t('contextStatusTokensValue', {
        total: formatCompactTokens(cumulative.total),
        cache: cumulative.cacheRate,
      }),
      hint: lastUsage ? t('contextStatusCache', { rate: usageCacheRate(lastUsage) }) : undefined,
    },
    {
      key: 'context',
      icon: <IconLayersOutline16 />,
      title: t('contextStatusContextLabel'),
      value: t('contextStatusContextValue', {
        percent: usage.percent,
        tokens: formatCompactTokens(usage.contentTokens),
      }),
    },
    {
      key: 'cost',
      icon: <IconCostOutline16 />,
      title: t('contextStatusCostLabel'),
      value:
        cumulativeCost.total > 0
          ? t('contextStatusCostValue', { amount: formatMoney(cumulativeCost.total) })
          : '—',
    },
  ]
  return (
    <div className={clsx(styles.bar, caveatHidden && styles.hidden)}>
      {cards.map((card) => (
        <button
          key={card.key}
          type="button"
          className={styles.card}
          title={card.hint}
          onClick={() => openContextManager()}
        >
          <span className={styles.cardHead}>
            <span className={styles.cardIcon}>{card.icon}</span>
            <span className={styles.cardTitle}>{card.title}</span>
          </span>
          <span className={styles.cardValue}>{card.value}</span>
        </button>
      ))}
    </div>
  )
}
