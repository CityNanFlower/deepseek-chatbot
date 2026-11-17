import { useEffect, useRef, useState, type ReactNode } from 'react'
import clsx from 'clsx'
import { pushEscLayer } from '../../app/shortcuts.js'
import { useTheme } from '../../app/theme.js'
import { useTranslate, type TranslationKey } from '../../i18n/index.js'
import { useWelcomeMode } from '../../modes/welcomeMode.js'
import { getReplyText } from '../../services/chat/reply.js'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import type { TtsVoice } from '../../services/api/speech.js'
import {
  closeVoiceCall,
  setVoiceCallScenario,
  setVoiceCallSearch,
  setVoiceCallVoice,
  toggleVoiceCallMic,
  toggleVoiceCallTextMode,
  useVoiceCall,
  type VoiceCallPhase,
} from '../../voice/callStore.js'
import { VOICE_SCENARIOS, type VoiceScenarioId } from '../../voice/scenarios.js'
import { IconCloseOutline16, IconPhoneOutline20, IconSlidersOutline16 } from '../base/icons.js'
import { Switch } from '../base/Switch.js'
import { showToast } from '../base/toastState.js'
import { usePresence } from '../base/usePresence.js'
import { VoiceSphere } from './VoiceSphere.js'
import styles from './VoiceCallOverlay.module.css'

const STATUS_KEYS: Record<VoiceCallPhase, TranslationKey> = {
  idle: 'voiceCallStatusIdle',
  listening: 'voiceCallStatusListening',
  transcribing: 'voiceCallStatusTranscribing',
  thinking: 'voiceCallStatusThinking',
  speaking: 'voiceCallStatusSpeaking',
}

const SCENARIO_NAME_KEYS: Record<VoiceScenarioId, TranslationKey> = {
  free: 'voiceCallScenarioFree',
  interview: 'voiceCallScenarioInterview',
  debate: 'voiceCallScenarioDebate',
  interpretation: 'voiceCallScenarioInterpretation',
  english: 'voiceCallScenarioEnglish',
}

type Sheet = 'scenario' | 'settings' | null

/**
 * 语音通话全屏层（双端同一版式）：
 * 深色流体球 + 实时字幕 + 麦克风/挂断/文字转录三键；顶部情景与设置。
 * 文字模式：页面以转录为主，语音球退到底部作为半透明背景。
 */
export const VoiceCallOverlay = () => {
  const t = useTranslate()
  const theme = useTheme()
  const open = useVoiceCall((state) => state.open)
  const phase = useVoiceCall((state) => state.phase)
  const micEnabled = useVoiceCall((state) => state.micEnabled)
  const sessionId = useVoiceCall((state) => state.sessionId)
  const startIndex = useVoiceCall((state) => state.startIndex)
  const userText = useVoiceCall((state) => state.userText)
  const assistantText = useVoiceCall((state) => state.assistantText)
  const textMode = useVoiceCall((state) => state.textMode)
  const voice = useVoiceCall((state) => state.voice)
  const searchEnabled = useVoiceCall((state) => state.searchEnabled)
  const scenario = useVoiceCall((state) => state.scenario)
  const level = useVoiceCall((state) => state.level)
  const session = useChatStore((state) =>
    sessionId !== null && Object.hasOwn(state.sessionCache, sessionId)
      ? state.sessionCache[sessionId]
      : undefined
  )
  const sessionTitle = useChatStore((state) => {
    if (sessionId === null) {
      return ''
    }
    return state.sessions.find((item) => item.id === sessionId)?.title ?? ''
  })
  const defaultModeId = useSettings((state) => state.defaultModeId)
  const showModeSelector = useSettings((state) => state.showModeSelector)
  const welcomeModeId = useWelcomeMode((state) => state.modeId)
  const modeId = session?.modeId ?? (showModeSelector ? welcomeModeId : defaultModeId)
  const { mounted, exiting } = usePresence(open, 200)
  const [sheet, setSheet] = useState<Sheet>(null)
  const captionsRef = useRef<HTMLDivElement>(null)
  const transcriptRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) {
      return
    }
    return pushEscLayer(() => {
      closeVoiceCall()
      return true
    })
  }, [open])

  useEffect(() => {
    if (!sheet) {
      return
    }
    return pushEscLayer(() => {
      setSheet(null)
      return true
    })
  }, [sheet])

  useEffect(() => {
    const element = textMode ? transcriptRef.current : captionsRef.current
    if (element) {
      element.scrollTop = element.scrollHeight
    }
  }, [userText, assistantText, textMode, session?.messages])

  if (!mounted) {
    return null
  }

  const messages = session ? getVisibleMessages(session).slice(startIndex) : []
  const scenarioLabel = t(SCENARIO_NAME_KEYS[scenario])
  const searchAvailable = modeId === 'chat'

  return (
    <div
      className={clsx(
        styles.overlay,
        theme === 'light' && styles.light,
        exiting ? styles.exiting : styles.entering
      )}
      role="dialog"
      aria-modal="true"
      aria-label={t('voiceCallTitle')}
    >
      <header className={styles.header}>
        <button
          type="button"
          className={styles.iconButton}
          aria-label={t('close')}
          onClick={closeVoiceCall}
        >
          <IconCloseOutline16 />
        </button>
        <div className={styles.heading}>
          <div className={styles.title}>{t('voiceCallTitle')}</div>
          {sessionTitle ? <div className={styles.subtitle}>{sessionTitle}</div> : null}
        </div>
        <button
          type="button"
          className={styles.scenarioPill}
          aria-label={t('voiceCallScenario')}
          onClick={() => setSheet('scenario')}
        >
          <span className={styles.scenarioDots} aria-hidden>
            <i />
            <i />
            <i />
            <i />
          </span>
          {scenarioLabel}
        </button>
        <button
          type="button"
          className={styles.iconButton}
          aria-label={t('voiceCallSettings')}
          onClick={() => setSheet('settings')}
        >
          <IconSlidersOutline16 />
        </button>
      </header>

      <main className={clsx(styles.stage, textMode && styles.stageText)}>
        {/* 语音球位置固定：通话/文字转录两种模式共用同一个居中锚点 */}
        <div className={styles.sphereAnchor} aria-hidden>
          <VoiceSphere phase={phase} voice={voice} level={level} />
        </div>
        {textMode ? (
          <div className={styles.transcript} ref={transcriptRef}>
            {messages.length === 0 ? (
              <p className={styles.transcriptEmpty}>{t('voiceCallTranscriptEmpty')}</p>
            ) : (
              messages.map((message) => {
                if (message.role === 'user') {
                  if (!message.content.trim()) {
                    return null
                  }
                  return (
                    <div key={message.id} className={clsx(styles.turn, styles.turnUser)}>
                      <span className={styles.turnRole}>{t('voiceCallRoleUser')}</span>
                      <p className={styles.turnText}>{message.content}</p>
                    </div>
                  )
                }
                const text = getReplyText(message).trim()
                if (!text) {
                  return null
                }
                return (
                  <div key={message.id} className={clsx(styles.turn, styles.turnAssistant)}>
                    <span className={styles.turnRole}>{t('voiceCallRoleAssistant')}</span>
                    <p className={styles.turnText}>{text}</p>
                  </div>
                )
              })
            )}
          </div>
        ) : (
          <div className={styles.liveLayer}>
            <div className={styles.status} role="status" aria-live="polite">
              <span className={styles.dots} aria-hidden>
                <i />
                <i />
                <i />
              </span>
              {t(STATUS_KEYS[phase])}
            </div>
            <div className={styles.captions} ref={captionsRef}>
              {userText ? (
                <p className={styles.caption}>
                  <span className={styles.role}>{t('voiceCallRoleUser')}</span>
                  {userText}
                </p>
              ) : null}
              {assistantText ? (
                <p className={clsx(styles.caption, styles.assistant)}>
                  <span className={styles.role}>{t('voiceCallRoleAssistant')}</span>
                  {assistantText}
                </p>
              ) : null}
              {!userText && !assistantText ? (
                <p className={styles.placeholder}>{t('voiceCallLiveCaptionEmpty')}</p>
              ) : null}
            </div>
          </div>
        )}
      </main>

      <footer className={styles.footer}>
        <button
          type="button"
          className={clsx(styles.circleButton, micEnabled && styles.micOn)}
          aria-label={t(micEnabled ? 'voiceCallMicOn' : 'voiceCallMicOff')}
          aria-pressed={micEnabled}
          onClick={() => void toggleVoiceCallMic()}
        >
          <span className={styles.micGlyph} aria-hidden>
            <span className={styles.micBody} />
            <span className={styles.micStand} />
            <span className={styles.micStem} />
            <span className={clsx(styles.micSlash, !micEnabled && styles.micSlashOn)} />
          </span>
        </button>

        <button
          type="button"
          className={styles.hangup}
          aria-label={t('voiceCallEnd')}
          onClick={closeVoiceCall}
        >
          <IconPhoneOutline20 />
        </button>

        <button
          type="button"
          className={clsx(styles.circleButton, textMode && styles.textOn)}
          aria-label={t('voiceCallTextMode')}
          aria-pressed={textMode}
          onClick={toggleVoiceCallTextMode}
        >
          <span className={styles.textGlyph}>字</span>
        </button>
      </footer>

      <div className={styles.hint}>{t('voiceCallHint')}</div>

      {sheet === 'scenario' ? (
        <SheetBackdrop onClose={() => setSheet(null)}>
          <div className={clsx(styles.sheet, styles.sheetTall)}>
            <div className={styles.sheetTitle}>{t('voiceCallScenario')}</div>
            <div className={styles.sheetList}>
              {VOICE_SCENARIOS.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  className={clsx(styles.scenarioOption, scenario === item.id && styles.optionOn)}
                  onClick={() => {
                    setVoiceCallScenario(item.id)
                    setSheet(null)
                    showToast({
                      key: 'voiceCallScenarioChanged',
                      params: { name: t(item.labelKey) },
                    })
                  }}
                >
                  <span className={styles.optionText}>
                    <span className={styles.optionName}>{t(item.labelKey)}</span>
                    <span className={styles.optionDesc}>{t(item.descKey)}</span>
                  </span>
                  {scenario === item.id ? <span className={styles.checkDot} /> : null}
                </button>
              ))}
            </div>
          </div>
        </SheetBackdrop>
      ) : null}

      {sheet === 'settings' ? (
        <SheetBackdrop onClose={() => setSheet(null)}>
          <div className={styles.sheet}>
            <div className={styles.sheetTitle}>{t('voiceCallSettings')}</div>
            <div className={styles.sheetSection}>
              <div className={styles.sheetLabel}>{t('voiceCallVoice')}</div>
              <div className={styles.voiceOptions}>
                {(
                  [
                    { value: 'stella', name: 'voiceStellaName', desc: 'voiceStellaDesc' },
                    { value: 'tide', name: 'voiceTideName', desc: 'voiceTideDesc' },
                  ] as const
                ).map((item) => (
                  <button
                    key={item.value}
                    type="button"
                    className={clsx(styles.voiceOption, voice === item.value && styles.optionOn)}
                    onClick={() => setVoiceCallVoice(item.value as TtsVoice)}
                  >
                    <span className={clsx(styles.voiceCapsule, styles[item.value])} aria-hidden>
                      <i />
                      <i />
                    </span>
                    <span className={styles.voiceName}>{t(item.name)}</span>
                    <span className={styles.optionDesc}>{t(item.desc)}</span>
                  </button>
                ))}
              </div>
            </div>
            <div className={styles.sheetSection}>
              <div className={styles.sheetRow}>
                <span className={styles.sheetLabel}>{t('voiceCallSearch')}</span>
                <Switch
                  on={searchEnabled}
                  onChange={(value) => {
                    if (searchAvailable) {
                      setVoiceCallSearch(value)
                    }
                  }}
                  ariaLabel={t('voiceCallSearch')}
                />
              </div>
              <div className={styles.optionDesc}>
                {t(searchAvailable ? 'voiceCallSearchDesc' : 'voiceCallSearchUnavailable')}
              </div>
            </div>
            <div className={styles.sheetNote}>{t('voiceCallThinkingOff')}</div>
          </div>
        </SheetBackdrop>
      ) : null}
    </div>
  )
}

/** 底部动作面板的遮罩；点击空白处关闭 */
const SheetBackdrop = ({ children, onClose }: { children: ReactNode; onClose: () => void }) => (
  <div
    className={styles.sheetBackdrop}
    onMouseDown={(event) => {
      if (event.target === event.currentTarget) {
        onClose()
      }
    }}
  >
    {children}
  </div>
)
