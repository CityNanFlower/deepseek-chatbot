import { useEffect, useRef, useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { analyzeSessionContext } from '../../context/budget.js'
import {
  CONTEXT_BUDGET_DESC_KEYS,
  CONTEXT_BUDGET_NAME_KEYS,
  CONTEXT_BUDGET_OPTIONS,
} from '../../context/labels.js'
import { summarizeContext } from '../../context/summarize.js'
import { effectiveLocale, useTranslate, type TranslationMessage } from '../../i18n/index.js'
import { classifyApiError } from '../../services/api/errors.js'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { selectSession, setSessionMemory, useChatStore } from '../../services/chat/store.js'
import { haptic } from '../../services/haptics.js'
import {
  setAutoMemory,
  setContextBudget,
  setContextManagerEnabled,
  useSettings,
} from '../../services/settings.js'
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
 * - 预算档位（保守/日常/大窗口）与自动整理记忆；
 * - 即使没有活动会话，也可以按会话列表查看上下文占用与记忆；
 * - 手动「整理上下文」：flash 非思考 2K 摘要 → session.memory；原始消息不删除。
 */
export const ContextManager = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const contextBudget = useSettings((state) => state.contextBudget)
  const enabled = useSettings((state) => state.contextManagerEnabled)
  const autoMemory = useSettings((state) => state.autoMemory)
  const activeId = useChatStore((state) => state.activeId)
  const sessions = useChatStore((state) => state.sessions)
  const sessionCache = useChatStore((state) => state.sessionCache)
  const loadErrors = useChatStore((state) => state.sessionLoadErrors)
  const [selectedId, setSelectedId] = useState<string | null>(activeId)
  const [busy, setBusy] = useState(false)
  const [clearOpen, setClearOpen] = useState(false)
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

  const usage = session ? analyzeSessionContext(session, contextBudget) : null
  const hasMessages = session ? getVisibleMessages(session).length > 0 : false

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
          {enabled ? null : (
            <div className={styles.infoNote}>{t('contextManagerDisabledNote')}</div>
          )}
          <div className={styles.inlineRow}>
            <span className={styles.inlineLabel}>{t('contextManagerAutoMemory')}</span>
            <Switch
              on={autoMemory}
              onChange={setAutoMemory}
              ariaLabel={t('contextManagerAutoMemory')}
            />
          </div>
          <div className={styles.meta}>{t('contextManagerAutoMemoryDesc')}</div>
          <div className={styles.meta}>
            {t(autoMemory ? 'contextManagerAutoMemoryOn' : 'contextManagerAutoMemoryOff')}
          </div>
        </section>

        <section className={styles.section}>
          <div className={styles.header}>
            <span className={styles.title}>{t('contextManagerBudgetProfile')}</span>
            <span className={styles.value}>{t(CONTEXT_BUDGET_DESC_KEYS[contextBudget])}</span>
          </div>
          <div
            className={styles.segments}
            role="radiogroup"
            aria-label={t('contextManagerBudgetProfile')}
          >
            {CONTEXT_BUDGET_OPTIONS.map((id) => (
              <button
                key={id}
                type="button"
                role="radio"
                aria-checked={contextBudget === id}
                className={clsx(styles.segment, contextBudget === id && styles.segmentOn)}
                onClick={() => {
                  if (contextBudget !== id) {
                    haptic('select')
                    setContextBudget(id)
                  }
                }}
              >
                <span className={styles.segmentName}>{t(CONTEXT_BUDGET_NAME_KEYS[id])}</span>
                <span className={styles.segmentDesc}>{t(CONTEXT_BUDGET_DESC_KEYS[id])}</span>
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
                limit: usage.limits.recentRounds,
              })}
            </div>
            <div className={styles.meta}>
              {t('contextManagerBreakdown', {
                system: format(usage.systemTokens),
                dialogue: format(usage.plan.includedTokens),
                output: format(usage.outputReserve),
              })}
            </div>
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
    </div>
  )
}
