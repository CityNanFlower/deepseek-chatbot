import clsx from 'clsx'
import {
  memo,
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  type PointerEvent,
} from 'react'
import {
  IconGlobeLanguageOutline14,
  IconKeyboardCircleOutline20,
  IconPaperclipOutline16,
  IconSendOutline16,
  IconStopFill16,
  IconThinkOutline14,
  IconVoiceCircleOutline20,
} from '../base/icons.js'
import { setSearch, setThinking, useSettings } from '../../services/settings.js'
import { useIsMobile } from '../../app/viewport.js'
import {
  sendMessage,
  setSessionCreateOptions,
  stopReply,
  useChatStore,
} from '../../services/chat/store.js'
import {
  addDraftFiles,
  EMPTY_DRAFT,
  getDraft,
  prepareDraftMessage,
  removeDraftAttachment,
  retryDraftAttachment,
  setDraftText,
  useDrafts,
} from '../../services/chat/drafts.js'
import { stopReadAloud } from '../../services/speech/readAloud.js'
import { haptic } from '../../services/haptics.js'
import { IconButton } from '../base/IconButton.js'
import { Tooltip } from '../base/Tooltip.js'
import { ensureApiKey } from '../settings/settingsDialogState.js'
import { DragMask, useFileDrop } from './DragMask.js'
import { showToast } from '../base/toastState.js'
import { ACCEPT, useUploads } from '../../services/attachments.js'
import { AttachPanel } from './AttachPanel.js'
import { useMobileSider } from '../sider/mobileSiderState.js'
import { setCaveatHidden } from './caveatState.js'
import { DraftAttachments } from './DraftAttachments.js'
import { HoldOverlay } from './HoldOverlay.js'
import { useVoiceInput } from './useVoiceInput.js'
import { VoiceButton } from './VoiceButton.js'
import { useTranslate, type TranslationKey } from '../../i18n/index.js'
import { MODE_PROFILES, type ModeId } from '../../modes/modes.js'
import { setWelcomeCreateTier, useWelcomeMode } from '../../modes/welcomeMode.js'
import styles from './ChatInput.module.css'

/**
 * 占位文案池（用户圈定：首条文案 + 原 2/3/6/7/8）。
 * - 无消息时固定「给 DeepSeek 发送消息」；
 * - 已有消息后从整个池中随机出现（含首条文案本身）；
 * - 用「会话 id + 轮数」做确定性伪随机：同一轮内稳定不闪，换轮/换会话会变。
 */
const PLACEHOLDER_TIPS: readonly TranslationKey[] = [
  'chatInputPlaceholderFirst',
  'chatInputPlaceholderTip2',
  'chatInputPlaceholderTip3',
  'chatInputPlaceholderTip6',
  'chatInputPlaceholderTip7',
  'chatInputPlaceholderTip8',
]

const pickPlaceholderKey = (seed: string): TranslationKey => {
  let hash = 0
  for (let index = 0; index < seed.length; index += 1) {
    hash = (hash * 31 + seed.charCodeAt(index)) | 0
  }
  return PLACEHOLDER_TIPS[Math.abs(hash) % PLACEHOLDER_TIPS.length]
}

/** 输入框：自适应高度的文本框 + 文件 + 深度思考与智能搜索开关 + 语音输入 + 发送 / 停止 */
export const ChatInput = memo(function ChatInput({
  sessionId,
  modeId,
  allowImages,
}: {
  sessionId: string | null
  /** 会话级模式（只读）：开关与工具按模式收放 */
  modeId: ModeId
  /** 会话绑定的模型支持视觉时才允许图片附件（v4-pro 纯文本） */
  allowImages: boolean
}) {
  // 切换目标时释放录音、转写和 DOM 状态；文字与附件由草稿服务保留。
  return (
    <Input
      key={sessionId === null ? 'new' : `session:${sessionId}`}
      sessionId={sessionId}
      modeId={modeId}
      allowImages={allowImages}
    />
  )
})

const Input = ({
  sessionId,
  modeId,
  allowImages,
}: {
  sessionId: string | null
  modeId: ModeId
  allowImages: boolean
}) => {
  const t = useTranslate()
  const draft = useDrafts((state) => state.drafts.get(sessionId) ?? EMPTY_DRAFT)
  const { text, attachments } = draft
  const setText = (value: string) => setDraftText(sessionId, value)
  const draftReady = useUploads((state) => prepareDraftMessage(draft, state.tasks) !== null)
  const streaming = useChatStore(
    (state) => sessionId !== null && Object.hasOwn(state.streaming, sessionId)
  )
  // 输入框占位文案：双端统一；首条固定「给 DeepSeek 发送消息」，之后按轮数轮换提示
  const roundCount = useChatStore((state) => {
    if (sessionId === null || !Object.hasOwn(state.sessionCache, sessionId)) {
      return 0
    }
    return state.sessionCache[sessionId].messages.filter((message) => message.role === 'user')
      .length
  })
  const placeholder =
    roundCount === 0
      ? t('chatInputPlaceholderFirst')
      : t(pickPlaceholderKey(`${sessionId ?? 'draft'}:${roundCount}`))
  const thinking = useSettings((state) => state.thinking)
  // 创作模式档位：欢迎页跟随选择状态，会话内跟随会话绑定（输入区一行切换）
  const welcomeCreateTier = useWelcomeMode((state) => state.createTier)
  const sessionCreateModel = useChatStore((state) =>
    sessionId !== null && Object.hasOwn(state.sessionCache, sessionId)
      ? state.sessionCache[sessionId].createModel
      : undefined
  )
  const createTier =
    sessionId === null
      ? welcomeCreateTier
      : sessionCreateModel === 'deepseek-v4-pro'
        ? 'pro'
        : 'flash'
  const setCreateTier = (tier: 'flash' | 'pro') => {
    if (sessionId === null) {
      setWelcomeCreateTier(tier)
    } else {
      setSessionCreateOptions(sessionId, {
        createModel: tier === 'pro' ? 'deepseek-v4-pro' : 'deepseek-flash',
      })
    }
  }
  const importingHistory = useChatStore((state) => state.importingHistory)
  const isMobile = useIsMobile()
  const search = useSettings((state) => state.search)
  const fileInputRef = useRef<HTMLInputElement>(null)
  const textareaRef = useRef<HTMLTextAreaElement>(null)
  const textareaWrapperRef = useRef<HTMLDivElement>(null)
  const togglesRef = useRef<HTMLDivElement>(null)
  const [attachOpen, setAttachOpen] = useState(false)
  const mobileSiderOpen = useMobileSider((state) => state.open)
  // 官方口径（用户实机确认）：打开侧边栏时更多面板默认关闭
  useEffect(() => {
    if (mobileSiderOpen) {
      setAttachOpen(false)
    }
  }, [mobileSiderOpen])
  const [focused, setFocused] = useState(false)
  /** 移动端「按住说话」条模式：输入框整块换成横条，与工具行之间加分割线 */
  const [holdBar, setHoldBar] = useState(false)
  // 切到按住说话条时沿用输入区原有高度，保证切换前后卡片不跳变
  const [holdHeight, setHoldHeight] = useState(0)
  /** 按住期间上滑超过阈值：松手取消而不是发送 */
  const [holdArmed, setHoldArmed] = useState(false)
  /** 按住说话：本次录音松手后直接发送，而不是插入光标处 */
  const holdModeRef = useRef(false)
  const holdActiveRef = useRef(false)
  const holdStartRef = useRef(0)
  const holdStartYRef = useRef(0)
  const sendRef = useRef<(afterVoice?: boolean) => void>(() => {})

  useLayoutEffect(() => {
    const toggles = togglesRef.current
    if (!toggles) {
      return
    }

    const updateLabels = () => {
      toggles.classList.remove(styles.collapsedToggles)
      toggles.classList.toggle(styles.collapsedToggles, toggles.scrollWidth > toggles.clientWidth)
    }

    updateLabels()
    const observer = new ResizeObserver(updateLabels)
    observer.observe(toggles)
    return () => observer.disconnect()
  }, [t])

  // 移动端键盘拉起或附件面板展开时隐藏 AI 生成提示行
  useEffect(() => {
    setCaveatHidden(isMobile && (attachOpen || focused))
    return () => setCaveatHidden(false)
  }, [isMobile, attachOpen, focused])

  const acceptFiles = (files: File[]) => {
    if (files.length === 0 || useChatStore.getState().importingHistory || !ensureApiKey()) {
      return
    }
    const error = addDraftFiles(sessionId, files, useSettings.getState().apiKey ?? '', {
      allowImages,
    })
    if (error) {
      showToast(error)
    }
  }
  const retryFile = useCallback(
    (id: string) => {
      if (!useChatStore.getState().importingHistory && ensureApiKey()) {
        retryDraftAttachment(sessionId, id, useSettings.getState().apiKey ?? '')
      }
    },
    [sessionId]
  )
  const removeFile = useCallback(
    (id: string) => {
      if (!useChatStore.getState().importingHistory) {
        removeDraftAttachment(sessionId, id)
      }
    },
    [sessionId]
  )
  const dragging = useFileDrop(acceptFiles)

  /** 按住说话松手后整段发送；点击录音的转写结果插入到光标处，并把光标移到插入内容之后 */
  const voice = useVoiceInput((transcript) => {
    if (holdModeRef.current) {
      holdModeRef.current = false
      setText(transcript)
      const state = useChatStore.getState()
      if (
        !state.importingHistory &&
        !(sessionId !== null && Object.hasOwn(state.streaming, sessionId))
      ) {
        sendRef.current(true)
      }
      return
    }
    const textarea = textareaRef.current
    const current = getDraft(sessionId).text
    const start = textarea?.selectionStart ?? current.length
    const end = textarea?.selectionEnd ?? current.length
    setText(current.slice(0, start) + transcript + current.slice(end))
    requestAnimationFrame(() => {
      textarea?.focus({ preventScroll: true })
      textarea?.setSelectionRange(start + transcript.length, start + transcript.length)
    })
  })

  // 欢迎页导入后会话 ID 不变，不能依赖卸载取消语音；订阅开始事件也覆盖快速完成的导入。
  const cancelVoice = voice.cancel
  useEffect(
    () =>
      useChatStore.subscribe((state, previous) => {
        if (state.importingHistory && !previous.importingHistory) {
          cancelVoice()
        }
      }),
    [cancelVoice]
  )

  // 移动端录音时整屏底部盖蓝色流体遮罩，输入区只留按住说话条
  const recording = voice.status === 'recording'

  // 按住说话：按下开始录音，松手转写并直接发送；不足 300ms 视为误触
  const beginHold = () => {
    if (
      !voice.available ||
      voice.status !== 'idle' ||
      useChatStore.getState().importingHistory ||
      !ensureApiKey()
    ) {
      return false
    }
    holdModeRef.current = true
    holdActiveRef.current = true
    holdStartRef.current = Date.now()
    setHoldArmed(false)
    void voice.toggle()
    return true
  }
  const startHold = (event: PointerEvent<HTMLButtonElement>) => {
    event.preventDefault()
    holdStartYRef.current = event.clientY
    if (beginHold()) {
      event.currentTarget.setPointerCapture(event.pointerId)
    }
  }
  const moveHold = (event: PointerEvent<HTMLButtonElement>) => {
    if (holdActiveRef.current) {
      setHoldArmed(holdStartYRef.current - event.clientY > 80)
    }
  }
  const endHold = () => {
    if (!holdActiveRef.current) {
      return
    }
    holdActiveRef.current = false
    if (holdArmed) {
      setHoldArmed(false)
      holdModeRef.current = false
      haptic('warning')
      voice.cancel()
      return
    }
    if (Date.now() - holdStartRef.current < 300) {
      holdModeRef.current = false
      voice.cancel()
      showToast({ key: 'voiceHoldHint' })
      return
    }
    if (voice.status === 'recording') {
      void voice.toggle()
    } else {
      holdModeRef.current = false
    }
  }
  const cancelHold = () => {
    if (!holdActiveRef.current) {
      return
    }
    holdActiveRef.current = false
    holdModeRef.current = false
    setHoldArmed(false)
    voice.cancel()
  }

  // 排队、上传中或上传失败的附件都留在输入框，全部上传成功后才能发送
  const canSend = !importingHistory && !streaming && voice.status === 'idle' && draftReady

  const send = (afterVoice = false) => {
    if (
      useChatStore.getState().importingHistory ||
      (!afterVoice && voice.status !== 'idle') ||
      !prepareDraftMessage(getDraft(sessionId), useUploads.getState().tasks)
    ) {
      return
    }
    // 文本与上传完成态由提交动作读取最新快照，不使用上一次渲染的草稿。
    if (!ensureApiKey() || !sendMessage(sessionId)) {
      return
    }
    haptic('send')
    stopReadAloud()
    if (isMobile) {
      textareaRef.current?.blur()
    } else {
      textareaRef.current?.focus()
    }
  }
  sendRef.current = send

  const submitButton =
    streaming && sessionId ? (
      <button
        type="button"
        className={styles.sendButton}
        aria-label={t('chatInputStopButtonTooltip')}
        onClick={() => {
          haptic('tap')
          stopReadAloud()
          stopReply(sessionId)
        }}
      >
        <IconStopFill16 />
      </button>
    ) : (
      <button
        type="button"
        className={clsx(styles.sendButton, !canSend && styles.disabled)}
        aria-label={t('send')}
        aria-disabled={!canSend}
        onClick={() => send()}
      >
        <IconSendOutline16 />
      </button>
    )

  return (
    <>
      <div
        data-swipe-ignore
        className={clsx(styles.wrapper, sessionId === null ? styles.home : styles.session)}
        onClick={(event) => {
          if (event.target === event.currentTarget) {
            textareaRef.current?.focus({ preventScroll: true })
          }
        }}
      >
        <DraftAttachments items={attachments} onRetry={retryFile} onRemove={removeFile} />
        {isMobile && holdBar ? (
          <button
            type="button"
            className={styles.holdBar}
            style={holdHeight ? { minHeight: holdHeight + 4 } : undefined}
            disabled={importingHistory || !voice.available}
            onPointerDown={startHold}
            onPointerMove={moveHold}
            onPointerUp={endHold}
            onPointerCancel={cancelHold}
            onLostPointerCapture={cancelHold}
            onContextMenu={(event) => event.preventDefault()}
          >
            {t('voiceHoldBar')}
          </button>
        ) : (
          <div className={styles.textareaWrapper} ref={textareaWrapperRef}>
            <textarea
              ref={textareaRef}
              className={styles.textarea}
              placeholder={placeholder}
              rows={2}
              // 移动端不自动聚焦，避免一打开就弹出键盘
              autoFocus={!isMobile}
              disabled={importingHistory}
              value={text}
              onChange={(event) => setText(event.target.value)}
              onFocus={() => setFocused(true)}
              onBlur={() => setFocused(false)}
              onMouseDown={(event) => {
                // 首次点击时手动聚焦，避免 Safari 把整个页面滚到输入框位置。
                if (
                  isMobile &&
                  event.button === 0 &&
                  document.activeElement !== event.currentTarget
                ) {
                  event.preventDefault()
                  event.currentTarget.focus({ preventScroll: true })
                }
              }}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
                  event.preventDefault()
                  send()
                }
              }}
              onPaste={(event) => {
                const files = Array.from(event.clipboardData.files)
                if (files.length > 0) {
                  event.preventDefault()
                  acceptFiles(files)
                }
              }}
            />
            <div className={styles.mirror} aria-hidden>
              {`${text}\n`}
            </div>
          </div>
        )}
        <div className={clsx(styles.functionRow, isMobile && holdBar && styles.functionRowDivided)}>
          {/* 深度思考 / 智能搜索开关，tooltip 在按钮上方 */}
          <div ref={togglesRef} className={styles.toggles}>
            {/* 创作模式：模型档（标准 flash / 强化 pro）占据开关行（深度思考/智能搜索的位置） */}
            {modeId === 'create' ? (
              <div
                role="radiogroup"
                aria-label={t('settingsCreateModelTier')}
                className={styles.tierGroup}
              >
                {(
                  [
                    { tier: 'flash', labelKey: 'modeTierFlash' },
                    { tier: 'pro', labelKey: 'modeTierPro' },
                  ] as const
                ).map(({ tier, labelKey }) => (
                  <button
                    key={tier}
                    type="button"
                    role="radio"
                    aria-checked={createTier === tier}
                    disabled={streaming}
                    className={clsx(styles.tierTab, createTier === tier && styles.tierTabOn)}
                    onClick={() => setCreateTier(tier)}
                  >
                    {t(labelKey)}
                  </button>
                ))}
              </div>
            ) : null}
            {/* 专家强制开思考、创作强制关（decisions §2），开关仅在极速模式出现；服务端搜索同样仅极速 */}
            {MODE_PROFILES[modeId].thinking === 'toggle' ? (
              <Tooltip content={t('deactivatedThinkTooltip')}>
                <button
                  type="button"
                  className={clsx(styles.toggle, thinking && styles.selected)}
                  aria-label={t('thinkingSwitch')}
                  aria-pressed={thinking}
                  onClick={() => setThinking(!thinking)}
                >
                  <IconThinkOutline14 />
                  <span className={styles.toggleLabel}>{t('thinkingSwitch')}</span>
                </button>
              </Tooltip>
            ) : null}
            {MODE_PROFILES[modeId].tools === 'url+search' ? (
              <Tooltip content={t('deactivatedSearchTooltip')}>
                <button
                  type="button"
                  className={clsx(styles.toggle, search && styles.selected)}
                  aria-label={t('search')}
                  aria-pressed={search}
                  onClick={() => setSearch(!search)}
                >
                  <IconGlobeLanguageOutline14 />
                  <span className={styles.toggleLabel}>{t('search')}</span>
                </button>
              </Tooltip>
            ) : null}
          </div>
          <div className={styles.right}>
            {isMobile ? (
              <>
                <button
                  type="button"
                  className={clsx(styles.circleButton, attachOpen && styles.circleButtonActive)}
                  aria-label={t('uploadFile')}
                  aria-expanded={attachOpen}
                  disabled={importingHistory || recording}
                  onClick={() => setAttachOpen(!attachOpen)}
                >
                  <IconPaperclipOutline16 />
                </button>
                {streaming || voice.status === 'transcribing' ? (
                  submitButton
                ) : holdBar && attachments.length === 0 ? (
                  <button
                    type="button"
                    className={styles.circleButton}
                    aria-label={t('voiceKeyboardSwitch')}
                    disabled={recording}
                    onClick={() => setHoldBar(false)}
                  >
                    <IconKeyboardCircleOutline20 />
                  </button>
                ) : text.trim() || attachments.length > 0 ? (
                  submitButton
                ) : (
                  <button
                    type="button"
                    className={clsx(styles.circleButton, !voice.available && styles.disabled)}
                    aria-label={t('voiceInput')}
                    aria-disabled={!voice.available}
                    onClick={() => {
                      if (voice.available && !importingHistory) {
                        setHoldHeight(textareaWrapperRef.current?.offsetHeight ?? 0)
                        setHoldBar(true)
                      }
                    }}
                  >
                    <IconVoiceCircleOutline20 />
                  </button>
                )}
              </>
            ) : (
              <>
                <VoiceButton
                  status={voice.status}
                  disabled={!voice.available}
                  seconds={voice.seconds}
                  onClick={() => {
                    if (
                      voice.status !== 'idle' ||
                      (!useChatStore.getState().importingHistory && ensureApiKey())
                    ) {
                      void voice.toggle()
                    }
                  }}
                />
                <IconButton
                  size="m"
                  tone="primary"
                  icon={<IconPaperclipOutline16 />}
                  tooltip={t('uploadFile')}
                  disabled={importingHistory}
                  onClick={() => ensureApiKey() && fileInputRef.current?.click()}
                />
                <input
                  ref={fileInputRef}
                  type="file"
                  multiple
                  hidden
                  accept={ACCEPT}
                  onChange={(event) => {
                    acceptFiles(Array.from(event.target.files ?? []))
                    event.target.value = ''
                  }}
                />
                {submitButton}
              </>
            )}
          </div>
        </div>
        {dragging ? <DragMask /> : null}
        {isMobile ? (
          <AttachPanel
            open={attachOpen}
            sessionId={sessionId}
            onPick={acceptFiles}
            onClose={() => setAttachOpen(false)}
          />
        ) : null}
      </div>
      {recording && isMobile ? (
        <HoldOverlay armed={holdArmed} getAnalyser={voice.getAnalyser} />
      ) : null}
    </>
  )
}
