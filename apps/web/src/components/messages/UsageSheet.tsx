import { useTranslate, type TranslationKey } from '../../i18n/index.js'
import type { AssistantMessage, Session } from '../../services/chat/types.js'
import {
  formatMoney,
  formatPrice,
  sessionCost,
  usageCost,
  type UsageCost,
} from '../../services/usagePricing.js'
import { Modal } from '../base/Modal.js'
import { formatCompactTokens } from '../../utils/tokens.js'
import styles from './UsageSheet.module.css'

const Row = ({
  label,
  tokens,
  rate,
  amount,
}: {
  label: TranslationKey
  tokens: number
  rate: number
  amount: number
}) => {
  const t = useTranslate()
  return (
    <div className={styles.row}>
      <span className={styles.rowLabel}>{t(label)}</span>
      <span className={styles.rowTokens}>{formatCompactTokens(tokens)} tok</span>
      <span className={styles.rowRate}>{t('usageRate', { price: formatPrice(rate) })}</span>
      <span className={styles.rowAmount}>{t('usageMoney', { amount: formatMoney(amount) })}</span>
    </div>
  )
}

const costRows = (cost: UsageCost) => (
  <>
    <Row
      label="usageSheetCacheHit"
      tokens={cost.cacheHitTokens}
      rate={cost.rate.cacheHit}
      amount={cost.cacheHitAmount}
    />
    <Row
      label="usageSheetCacheMiss"
      tokens={cost.cacheMissTokens}
      rate={cost.rate.cacheMiss}
      amount={cost.cacheMissAmount}
    />
    <Row
      label="usageSheetOutput"
      tokens={cost.outputTokens}
      rate={cost.rate.output}
      amount={cost.outputAmount}
    />
  </>
)

/** 本轮用量明细（对齐官方额度面板）：峰/闲、三类单价/用量/金额 + 会话累计。 */
export const UsageSheet = ({
  open,
  message,
  session,
  onClose,
}: {
  open: boolean
  message: AssistantMessage
  session: Session
  onClose: () => void
}) => {
  const t = useTranslate()
  if (!message.usage) {
    return (
      <Modal open={open} title={t('usageSheetTitle')} closable onClose={onClose}>
        <div className={styles.empty}>{t('usageSheetNoUsage')}</div>
      </Modal>
    )
  }
  const cost = usageCost(message.usage, message.model, message.createdAt)
  const cumulative = sessionCost(session.messages)
  const searches = message.usage.server_tool_use?.web_search_requests ?? 0
  return (
    <Modal
      open={open}
      title={t('usageSheetTitle')}
      closable
      onClose={onClose}
      footer={
        <div className={styles.cumulative}>
          <span>{t('usageSheetCumulative')}</span>
          <strong>{t('usageMoney', { amount: formatMoney(cumulative.total) })}</strong>
        </div>
      }
    >
      <div className={styles.body}>
        <div className={styles.period}>
          <span className={cost.period === 'peak' ? styles.peak : styles.offPeak}>
            {t(cost.period === 'peak' ? 'usageSheetPeriodPeak' : 'usageSheetPeriodOffPeak')}
          </span>
          <span className={styles.total}>
            {t('usageSheetTotal')} {t('usageMoney', { amount: formatMoney(cost.total) })}
          </span>
        </div>
        <div className={styles.table}>{costRows(cost)}</div>
        {searches > 0 ? (
          <div className={styles.footnote}>
            {t('usageSheetSearchRequests', { count: searches })}
          </div>
        ) : null}
        <div className={styles.footnote}>
          {t('usageSheetPeakOffPeak', {
            peak: formatMoney(cumulative.peakTotal),
            offPeak: formatMoney(cumulative.offPeakTotal),
          })}
        </div>
      </div>
    </Modal>
  )
}
