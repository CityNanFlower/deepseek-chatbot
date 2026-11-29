import { useEffect, useRef, useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { analyzeSessionContext } from '../../context/budget.js'
import {
  CONTEXT_BUDGET_DESC_KEYS,
  CONTEXT_BUDGET_NAME_KEYS,
  CONTEXT_BUDGET_OPTIONS,
  contextBudgetLabelKey,
} from '../../context/labels.js'
import { limitsForBudget } from '../../context/profiles.js'
import { summarizeContext } from '../../context/summarize.js'
import { effectiveLocale, useTranslate, type TranslationKey, type TranslationMessage } from '../../i18n/index.js'
import { classifyApiError } from '../../services/api/errors.js'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { selectSession, setSessionMemory, useChatStore } from '../../services/chat/store.js'
import { haptic } from '../../services/haptics.js'
import {
  setContextBudget,
  setContextBudgetCustomK,
  setContextManagerEnabled,
  useSettings,
} from '../../services/settings.js'
import { formatMoney, sessionCost } from '../../services/usagePricing.js'
import { formatCompactTokens } from '../../utils/tokens.js'
import { Button } from '../base/Button.js'
import { Modal } from '../base/Modal.js'
import { Switch } from '../base/Switch.js'
import { showToast } from '../base/toastState.js'
import styles from './ContextManager.module.css'

const describeCompactError = (error: unknown): TranslationMessage => {
  switch (classifyApiError(error)) {
    case 'unauthorized':
      return { key: 'apiKeyInvalidRetry' }
    case 'insufficientBalance':
      return { key: 'insufficientBalance' }
    case 'rateLimited':
      return { key: 'rateLimited' }
    case 'network':
      return { key: 'commonNetworkErrorToast' }
    default:
      return { key: 'contextManagerCompactFailed' }
  }
}

/**
 * 上下文与记忆（#5，设置 → 开发者工具）：
 * - 总开关：开启后才显示 token 消耗/输入框状态卡，并按预算裁剪、注入长期记忆；
 * - 预算档位（保守/日常/大窗口）；自动压缩随总开关生效，不单独开关；
 * - 即使没有活动会话，也可以按会话列表查看上下文占用与记忆；
 * - 手动「整理上下文」：flash 非思考 2K 摘要 → session.memory；原始消息不删除。
 */
export const ContextManager = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const contextBudget = useSettings((state) => state.contextBudget)
  const customK = useSettings((state) => state.contextBudgetCustomK)
  const enabled = useSettings((state) => state.contextManagerEnabled)
  const activeId = useChatStore((state) => state.activeId)
  const sessions = useChatStore((state) => state.sessions)
  const sessionCache = useChatStore((state) => state.sessionCache)
  const loadErrors = useChatStore((state) => state.sessionLoadErrors)
  const [selectedId, setSelectedId] = useState<string | null>(activeId)
  const [busy, setBusy] = useState(false)
  const [clearOpen, setClearOpen] = useState(false)
  const [customOpen, setCustomOpen] = useState(false)
  const [customDraft, setCustomDraft] = useState(customK)
  const controllerRef = useRef<AbortController | null>(null)
  const format = (value: number) => new Intl.NumberFormat(locale).format(value)
  const session =
    selectedId && Object.hasOwn(sessionCache, selectedId) ? sessionCache[selectedId] : undefined
  const streaming = useChatStore((state) =>
    selectedId ? Object.hasOwn(state.streaming, selectedId) : false
  )

  useEffect(() => {
    if (activeId) {
      setSelectedId(activeId)
    }
  }, [activeId])

  useEffect(
    () => () => {
      controllerRef.current?.abort()
    },
    []
  )

  const pickSession = (id: string) => {
    haptic('select')
    setSelectedId(id)
    selectSession(id)
  }

  const compact = async () => {
    if (!session || busy || streaming) {
      return
    }
    const apiKey = useSettings.getState().apiKey
    if (!apiKey) {
      showToast({ key: 'contextManagerNoKey', type: 'error' })
      return
    }
    const visible = getVisibleMessages(session)
    if (visible.length === 0) {
      showToast({ key: 'contextManagerNoMessages' })
      return
    }
    const controller = new AbortController()
    controllerRef.current = controller
    setBusy(true)
    try {
      const summary = await summarizeContext(apiKey, visible, session.memory, controller.signal)
      if (!controller.signal.aborted) {
        if (setSessionMemory(session.id, summary)) {
          haptic('success')
          showToast({ key: 'contextManagerCompactDone' })
        }
      }
    } catch (error) {
      if (!controller.signal.aborted) {
        haptic('error')
        showToast({ ...describeCompactError(error), type: 'error' })
      }
    } finally {
      if (controllerRef.current === controller) {
        controllerRef.current = null
      }
      setBusy(false)
    }
  }

  const usage = session ? analyzeSessionContext(session, contextBudget, customK) : null
  const hasMessages = session ? getVisibleMessages(session).length > 0 : false
  const modeId = session?.modeId ?? 'chat'
  const modeLabel = t(
    modeId === 'expert' ? 'modeExpertName' : modeId === 'create' ? 'modeCreateName' : 'modeChatName'
  )
  const effectiveLimit =
    usage?.limits.softLimit ?? limitsForBudget(contextBudget, modeId, customK).softLimit
  const cumulativeCost = session ? sessionCost(getVisibleMessages(session)) : null
  const budgetRows = [
    {
      key: 'follow',
      name: t('contextManagerBudgetFollow'),
      desc: t('contextManagerBudgetFollowDesc'),
      selected: contextBudget === 'follow',
      value: `${modeLabel} ${formatCompactTokens(
        limitsForBudget('follow', modeId, customK).softLimit
      )}`,
      onClick: () => setContextBudget('follow'),
    },
    ...CONTEXT_BUDGET_OPTIONS.map((id) => ({
      key: id,
      name: t(CONTEXT_BUDGET_NAME_KEYS[id]),
      desc: t(CONTEXT_BUDGET_DESC_KEYS[id]),
      selected: contextBudget === id,
      value: null,
      onClick: () => setContextBudget(id),
    })),
    {
      key: 'custom',
      name: t('contextManagerBudgetCustom'),
      desc: t('contextManagerBudgetCustomDesc'),
      selected: contextBudget === 'custom',
      value: contextBudget === 'custom' ? `${customK}K` : null,
      onClick: () => {
        setCustomDraft(customK)
        setCustomOpen(true)
      },
    },
  ]
  const breakdownRows: { key: TranslationKey; value: number }[] = usage
    ? [
        { key: 'contextBreakdownSystem', value: usage.breakdown.systemPrompt },
        { key: 'contextBreakdownMemory', value: usage.breakdown.memory },
        { key: 'contextBreakdownTools', value: usage.breakdown.tools },
        { key: 'contextBreakdownUser', value: usage.breakdown.userMessages },
        { key: 'contextBreakdownAttachments', value: usage.breakdown.attachments },
        { key: 'contextBreakdownAssistant', value: usage.breakdown.assistantMessages },
        { key: 'contextBreakdownToolResults', value: usage.breakdown.toolResults },
        { key: 'contextBreakdownOutput', value: usage.breakdown.outputReserve },
      ]
    : []

  return (
    <div className={clsx(styles.root, isMobile && styles.rootMobile)}>
      <>
        <section className={styles.section}>
          <div className={styles.header}>
            <span className={styles.title}>{t('contextManagerEnabled')}</span>
            <Switch
              on={enabled}
              onChange={(value) => {
                haptic(value ? 'success' : 'warning')
                setContextManagerEnabled(value)
              }}
              ariaLabel={t('contextManagerEnabled')}
            />
          </div>
          <div className={styles.meta}>{t('contextManagerEnabledDesc')}</div>
          {enabled ? (
            <div className={styles.meta}>{t('contextManagerAutoMemoryFollows')}</div>
          ) : (
            <div className={styles.infoNote}>{t('contextManagerDisabledNote')}</div>
          )}
        </section>

        <section className={styles.section}>
          <div className={styles.header}>
            <span className={styles.title}>{t('contextManagerBudgetProfile')}</span>
            <span className={styles.value}>
              {t(contextBudgetLabelKey(contextBudget))} ·{' '}
              {`${formatCompactTokens(effectiveLimit)} tokens`}
            </span>
          </div>
          <div
            className={styles.budgetList}
            role="radiogroup"
            aria-label={t('contextManagerBudgetProfile')}
          >
            {budgetRows.map((row) => (
              <button
                key={row.key}
                type="button"
                role="radio"
                aria-checked={row.selected}
                className={clsx(styles.budgetRow, row.selected && styles.budgetRowOn)}
                onClick={() => {
                  if (row.selected) {
                    if (row.key === 'custom') {
                      setCustomDraft(customK)
                      setCustomOpen(true)
                    }
                    return
                  }
                  haptic('select')
                  row.onClick()
                }}
              >
                <span className={styles.budgetText}>
                  <span className={styles.budgetName}>{row.name}</span>
                  <span className={styles.budgetDesc}>{row.desc}</span>
                </span>
                {row.value ? <span className={styles.budgetValue}>{row.value}</span> : null}
                <span className={clsx(styles.budgetCheck, row.selected && styles.budgetCheckOn)} />
              </button>
            ))}
          </div>
          <div className={styles.meta}>{t('contextManagerBudgetHint')}</div>
        </section>

        <section className={styles.section}>
          <div className={styles.header}>
            <span className={styles.title}>{t('contextManagerSessions')}</span>
          </div>
          {sessions.length === 0 ? (
            <div className={styles.meta}>{t('contextManagerEmpty')}</div>
          ) : (
            <div className={styles.sessionList}>
              {sessions.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  className={clsx(styles.sessionRow, item.id === selectedId && styles.sessionRowOn)}
                  onClick={() => pickSession(item.id)}
                >
                  <span className={styles.sessionTitle}>{item.title || t('untitledChat')}</span>
                  <span className={styles.sessionMeta}>
                    {item.id === selectedId && usage
                      ? t('contextManagerSessionMeta', {
                          rounds: usage.plan.totalRounds,
                          tokens: formatCompactTokens(usage.contentTokens),
                        })
                      : item.pinned
                        ? t('sessionHistoryPinnedLabel')
                        : ''}
                  </span>
                </button>
              ))}
            </div>
          )}
          {selectedId && !session ? (
            <div className={styles.meta}>
              {loadErrors[selectedId] ? t('sessionLoadFailed') : t('contextManagerSessionLoading')}
            </div>
          ) : null}
        </section>
      </>
      {session && usage ? (
        <>
          <section className={styles.section}>
            <div className={styles.header}>
              <span className={styles.title}>{t('contextManagerBudget')}</span>
              <span className={styles.value}>
                {t('contextManagerBudgetValue', {
                  used: format(usage.contentTokens),
                  limit: format(usage.softLimit),
                })}
              </span>
            </div>
            <div
              className={styles.bar}
              role="progressbar"
              aria-label={t('contextManagerBudget')}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={usage.percent}
            >
              <span
                className={clsx(
                  styles.barFill,
                  usage.shouldCompact && styles.barWarn,
                  usage.overSoftLimit && styles.barOver
                )}
                style={{ width: `${Math.max(2, usage.percent)}%` }}
              />
            </div>
            <div className={styles.meta}>
              {t('contextManagerRoundsValue', {
                included: usage.plan.includedRounds,
                total: usage.plan.totalRounds,
              })}
            </div>
            <div className={styles.meta}>
              {t('contextManagerBreakdown', {
                system: format(usage.systemTokens),
                dialogue: format(usage.plan.includedTokens),
                output: format(usage.outputReserve),
              })}
            </div>
            <div className={styles.breakdown}>
              {breakdownRows.map((row) => (
                <div key={row.key} className={styles.breakdownRow}>
                  <span>{t(row.key)}</span>
                  <span className={styles.breakdownValue}>{format(row.value)}</span>
                </div>
              ))}
            </div>
            {usage.cumulativeUsage.total > 0 ? (
              <div className={styles.meta}>
                {t('contextManagerCumulative', {
                  input: format(usage.cumulativeUsage.input),
                  output: format(usage.cumulativeUsage.output),
                  cache: usage.cumulativeUsage.cacheRate,
                })}
              </div>
            ) : null}
            {cumulativeCost && cumulativeCost.total > 0 ? (
              <div className={styles.meta}>
                {t('contextManagerCumulativeCost', {
                  amount: formatMoney(cumulativeCost.total),
                })}
              </div>
            ) : null}
            {usage.plan.droppedRounds > 0 ? (
              <div className={styles.meta}>
                {t('contextManagerDroppedValue', {
                  dropped: usage.plan.droppedRounds,
                  tokens: format(usage.plan.totalTokens - usage.plan.includedTokens),
                })}
              </div>
            ) : null}
            {usage.shouldCompact ? (
              <div className={styles.advice}>{t('contextManagerAdvice')}</div>
            ) : null}
            {usage.lastUsage ? (
              <div className={styles.meta}>
                {t('contextManagerLastUsage', {
                  input: format(usage.lastUsage.input),
                  cached: format(usage.lastUsage.cached),
                  output: format(usage.lastUsage.output),
                  total: format(usage.lastUsage.total),
                })}
              </div>
            ) : null}
          </section>
        </>
      ) : null}
      {session ? (
        <>
          <section className={styles.section}>
            <div className={styles.header}>
              <span className={styles.title}>{t('contextManagerMemory')}</span>
              {session.memory ? (
                <button
                  type="button"
                  className={styles.textButton}
                  onClick={() => setClearOpen(true)}
                >
                  {t('contextManagerClearMemory')}
                </button>
              ) : null}
            </div>
            {session.memory ? (
              <>
                <div className={styles.memory}>{session.memory}</div>
                <div className={styles.meta}>
                  {t('contextManagerMemoryValue', { count: session.memory.length })}
                </div>
              </>
            ) : (
              <div className={styles.meta}>{t('contextManagerMemoryEmpty')}</div>
            )}
            <div className={styles.actions}>
              <Button
                variant="primary"
                size="m"
                disabled={busy || streaming || !hasMessages}
                onClick={() => void compact()}
              >
                {t(busy ? 'contextManagerCompacting' : 'contextManagerCompact')}
              </Button>
            </div>
          </section>

          <div className={styles.note}>{t('contextManagerEstimateNote')}</div>

          <Modal
            open={clearOpen}
            title={t('contextManagerClearTitle')}
            onClose={() => setClearOpen(false)}
            footer={
              <div className={styles.clearActions}>
                <Button variant="outlined" autoFocus onClick={() => setClearOpen(false)}>
                  {t('cancel')}
                </Button>
                <Button
                  variant="danger"
                  onClick={() => {
                    setSessionMemory(session.id, null)
                    setClearOpen(false)
                    haptic('warning')
                    showToast({ key: 'contextManagerCleared' })
                  }}
                >
                  {t('contextManagerClearConfirm')}
                </Button>
              </div>
            }
          >
            {t('contextManagerClearDesc')}
          </Modal>
        </>
      ) : null}
      <Modal
        open={customOpen}
        title={t('contextManagerBudgetCustomTitle')}
        onClose={() => setCustomOpen(false)}
        footer={
          <div className={styles.clearActions}>
            <Button variant="outlined" onClick={() => setCustomOpen(false)}>
              {t('cancel')}
            </Button>
            <Button
              variant="primary"
              onClick={() => {
                setContextBudgetCustomK(customDraft)
                setContextBudget('custom')
                setCustomOpen(false)
                haptic('select')
              }}
            >
              {t('save')}
            </Button>
          </div>
        }
      >
        <div className={styles.meta}>
          {t('contextManagerBudgetCustomValue', { k: customDraft })}
        </div>
        <input
          type="range"
          min={16}
          max={512}
          step={16}
          value={customDraft}
          aria-label={t('contextManagerBudgetCustomTitle')}
          className={styles.budgetRange}
          onChange={(event) => setCustomDraft(Number(event.target.value))}
        />
      </Modal>
    </div>
  )
}
