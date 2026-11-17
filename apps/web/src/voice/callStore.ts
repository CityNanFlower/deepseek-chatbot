import { create } from 'zustand'
import { getVisibleMessages } from '../services/chat/branches.js'
import { getReplyText } from '../services/chat/reply.js'
import {
  sendTextMessage,
  stopReply,
  useChatStore,
  type MessageOverrides,
} from '../services/chat/store.js'
import { haptic } from '../services/haptics.js'
import { showToast } from '../components/base/toastState.js'
import { ensureApiKey } from '../components/settings/settingsDialogState.js'
import { transcribe } from '../services/api/speech.js'
import type { TtsVoice } from '../services/api/speech.js'
import { useSettings, setTtsVoice } from '../services/settings.js'
import { stopReadAloud } from '../services/speech/readAloud.js'
import { startContinuousRecorder, type ContinuousRecorder } from './continuousRecorder.js'
import { scenarioSystemSuffix, type VoiceScenarioId } from './scenarios.js'
import { closeVoiceAudio, createSpeaker, primeVoiceAudio, type CallSpeaker } from './speaker.js'

/**
 * 语音通话（实时聊天模式）：
 * - 连续聆听：麦克风保持开启，VAD 在每段话结束后产出 WAV → 整段 ASR → 流式回答；
 * - 打断：回答播放/思考期间用户开口，立即停播并停止生成，继续收音；
 * - 默认关闭深度思考（降低首字延迟）；智能搜索按需开启（仅极速模式）；
 * - 情景（面试/辩论/同传/英语陪练）通过 system 尾注只影响本轮，不写入会话快照。
 */
export type VoiceCallPhase = 'idle' | 'listening' | 'transcribing' | 'thinking' | 'speaking'

type VoiceCallState = {
  open: boolean
  phase: VoiceCallPhase
  /** 麦克风开关（关闭时释放音轨） */
  micEnabled: boolean
  /** 本次通话所在会话；欢迎页发起时为 null，首轮自动建会话 */
  sessionId: string | null
  /** 通话开始时会话已有消息数，用于文字模式只显示通话内容 */
  startIndex: number
  userText: string
  assistantText: string
  /** 文字转录模式：页面以文字为主，语音球退到背景 */
  textMode: boolean
  voice: TtsVoice
  searchEnabled: boolean
  scenario: VoiceScenarioId
  /** 实时音量 0–1，驱动球体流体 */
  level: number
}

export const useVoiceCall = create<VoiceCallState>(() => ({
  open: false,
  phase: 'idle',
  micEnabled: false,
  sessionId: null,
  startIndex: 0,
  userText: '',
  assistantText: '',
  textMode: false,
  voice: 'stella',
  searchEnabled: false,
  scenario: 'free',
  level: 0,
}))

/** 正常说话阈值（与 continuousRecorder 默认一致） */
const SPEECH_THRESHOLD = 0.022
/** 回答播放期间提高阈值，降低扬声器回声误触发 */
const SPEAKING_THRESHOLD = 0.06

type Runtime = {
  operation: number
  sessionId: string | null
  recorder: ContinuousRecorder | null
  controller: AbortController | null
  speaker: CallSpeaker | null
  unsubscribe: (() => void) | null
  pending: Blob[]
  processing: boolean
  micEnabled: boolean
  assistantActive: boolean
  voice: TtsVoice
  searchEnabled: boolean
  scenario: VoiceScenarioId
  ttsErrorShown: boolean
}

let runtime: Runtime | null = null

const setState = (partial: Partial<VoiceCallState>) => useVoiceCall.setState(partial)

/** 仅在运行时仍有效时更新 UI，避免关闭后旧回调改状态 */
const patch = (rt: Runtime, partial: Partial<VoiceCallState>) => {
  if (runtime === rt) {
    useVoiceCall.setState(partial)
  }
}

/** 语音通话依赖安全上下文、麦克风与 Web Audio（与语音输入同一限制） */
export const voiceCallAvailable = (): boolean =>
  typeof window !== 'undefined' &&
  window.isSecureContext &&
  typeof navigator.mediaDevices?.getUserMedia === 'function' &&
  typeof AudioContext !== 'undefined'

const setThreshold = (rt: Runtime, speaking: boolean) => {
  rt.recorder?.setThreshold(speaking ? SPEAKING_THRESHOLD : SPEECH_THRESHOLD)
}

const releaseAssistant = (rt: Runtime) => {
  rt.unsubscribe?.()
  rt.unsubscribe = null
  rt.speaker?.stop()
  rt.speaker = null
  rt.assistantActive = false
  setThreshold(rt, false)
}

export const openVoiceCall = () => {
  if (useVoiceCall.getState().open) {
    return
  }
  if (!voiceCallAvailable()) {
    showToast({ key: 'voiceCallUnsupported', type: 'error' })
    return
  }
  // 语音通话仅移动端提供（桌面端不展示入口，也拒绝程序化打开）
  if (window.matchMedia('(min-width: 768px)').matches) {
    return
  }
  if (!ensureApiKey()) {
    return
  }
  const chat = useChatStore.getState()
  if (chat.importingHistory) {
    return
  }
  if (chat.activeId !== null && Object.hasOwn(chat.streaming, chat.activeId)) {
    showToast({ key: 'voiceCallBusy' })
    return
  }
  stopReadAloud()
  // 在用户手势内解锁音频，后续异步 TTS 才能直接播放
  primeVoiceAudio()
  const session = chat.activeId !== null ? chat.sessionCache[chat.activeId] : undefined
  const startIndex = session ? getVisibleMessages(session).length : 0
  const rt: Runtime = {
    operation: 0,
    sessionId: chat.activeId,
    recorder: null,
    controller: null,
    speaker: null,
    unsubscribe: null,
    pending: [],
    processing: false,
    micEnabled: false,
    assistantActive: false,
    voice: useSettings.getState().ttsVoice,
    searchEnabled: false,
    scenario: 'free',
    ttsErrorShown: false,
  }
  runtime = rt
  setState({
    open: true,
    phase: 'idle',
    micEnabled: false,
    sessionId: chat.activeId,
    startIndex,
    userText: '',
    assistantText: '',
    textMode: false,
    voice: rt.voice,
    searchEnabled: false,
    scenario: 'free',
    level: 0,
  })
  haptic('callStart')
  void startRecorder(rt)
}

const handleRecorderError = (rt: Runtime, error: unknown) => {
  const denied =
    error instanceof DOMException &&
    (error.name === 'NotAllowedError' || error.name === 'SecurityError')
  rt.micEnabled = false
  patch(rt, {
    micEnabled: false,
    phase: rt.assistantActive ? useVoiceCall.getState().phase : 'idle',
  })
  showToast({ key: denied ? 'voiceCallMicDenied' : 'voiceCallMicError', type: 'error' })
}

const startRecorder = async (rt: Runtime) => {
  try {
    const recorder = await startContinuousRecorder({
      onUtterance: (audio) => {
        if (runtime !== rt) {
          return
        }
        rt.pending.push(audio)
        void processQueue(rt)
      },
      onSpeechStart: () => {
        if (runtime !== rt) {
          return
        }
        // 回答中用户开口 = barge-in；如果只是正常聆听，什么都不做
        if (rt.assistantActive) {
          interruptAssistant(rt)
        }
      },
      onLevel: (level) => {
        if (runtime === rt) {
          useVoiceCall.setState({ level: Math.min(1, level / 0.15) })
        }
      },
      onError: (error) => {
        if (runtime === rt) {
          handleRecorderError(rt, error)
        }
      },
    })
    if (runtime !== rt) {
      recorder.stop()
      return
    }
    rt.recorder = recorder
    const enabled = await recorder.setEnabled(true)
    if (runtime !== rt) {
      recorder.stop()
      return
    }
    rt.micEnabled = enabled
    patch(rt, {
      micEnabled: enabled,
      phase: enabled ? (rt.assistantActive ? useVoiceCall.getState().phase : 'listening') : 'idle',
    })
  } catch (error) {
    if (runtime === rt) {
      handleRecorderError(rt, error)
    }
  }
}

export const closeVoiceCall = () => {
  const rt = runtime
  if (!rt) {
    return
  }
  runtime = null
  rt.operation += 1
  rt.controller?.abort()
  rt.controller = null
  rt.recorder?.stop()
  rt.recorder = null
  releaseAssistant(rt)
  rt.pending = []
  if (rt.sessionId && Object.hasOwn(useChatStore.getState().streaming, rt.sessionId)) {
    stopReply(rt.sessionId)
  }
  closeVoiceAudio()
  setState({
    open: false,
    phase: 'idle',
    micEnabled: false,
    sessionId: null,
    startIndex: 0,
    userText: '',
    assistantText: '',
    textMode: false,
    level: 0,
  })
  haptic('callEnd')
}

/** 打断当前回答：停播 + 停止生成，麦克风保持监听 */
const interruptAssistant = (rt: Runtime) => {
  if (!rt.assistantActive) {
    return
  }
  haptic('warning')
  releaseAssistant(rt)
  if (rt.sessionId && Object.hasOwn(useChatStore.getState().streaming, rt.sessionId)) {
    stopReply(rt.sessionId)
  }
  patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
}

/** 等待被停止的上一轮流收尾（最多 2 秒），避免紧接着的语音轮被误判为「生成中」 */
const waitForStreamEnd = (sessionId: string) =>
  new Promise<void>((resolve) => {
    if (!Object.hasOwn(useChatStore.getState().streaming, sessionId)) {
      resolve()
      return
    }
    let timer = 0
    const unsubscribe = useChatStore.subscribe((state) => {
      if (!Object.hasOwn(state.streaming, sessionId)) {
        window.clearTimeout(timer)
        unsubscribe()
        resolve()
      }
    })
    timer = window.setTimeout(() => {
      unsubscribe()
      resolve()
    }, 2000)
  })

/** 监听本轮回答：文本增量交给 speaker，结束后等播放完毕回到聆听 */
const followReply = (rt: Runtime, sessionId: string) => {
  const operation = rt.operation
  let replyDone = false
  const read = () => {
    if (runtime !== rt) {
      return
    }
    const state = useChatStore.getState()
    const session = Object.hasOwn(state.sessionCache, sessionId)
      ? state.sessionCache[sessionId]
      : undefined
    if (!session) {
      return
    }
    const last = getVisibleMessages(session)
      .filter((message) => message.role === 'assistant')
      .at(-1)
    if (!last) {
      return
    }
    const text = getReplyText(last)
    if (text) {
      patch(rt, { assistantText: text })
      rt.speaker?.pushText(text)
    }
    const streaming = Object.hasOwn(state.streaming, sessionId)
    if (streaming || replyDone) {
      return
    }
    replyDone = true
    rt.unsubscribe?.()
    rt.unsubscribe = null
    if (last.status === 'error') {
      releaseAssistant(rt)
      patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
      showToast({ key: 'voiceCallReplyFailed', type: 'error' })
      haptic('error')
      return
    }
    const speaker = rt.speaker
    if (!speaker) {
      rt.assistantActive = false
      patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
      return
    }
    void speaker
      .finish()
      .then(() => {
        if (runtime === rt && rt.operation === operation) {
          rt.assistantActive = false
          setThreshold(rt, false)
          patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
        }
      })
      .catch(() => {
        // 打断会 reject；interruptAssistant 已把状态切回聆听，这里不覆盖。
      })
  }
  rt.unsubscribe = useChatStore.subscribe(read)
  read()
}

/** 提交一轮转写文本，并开始播放回答 */
const sendTurn = async (rt: Runtime, text: string): Promise<boolean> => {
  const apiKey = useSettings.getState().apiKey
  if (!apiKey) {
    patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
    showToast({ key: 'contextManagerNoKey', type: 'error' })
    return false
  }
  const overrides: MessageOverrides = {
    // 语音通话固定关闭深度思考，缩短首字延迟
    thinking: false,
    search: rt.searchEnabled,
    systemSuffix: scenarioSystemSuffix(rt.scenario),
  }
  let sessionId = sendTextMessage(rt.sessionId, text, overrides)
  if (!sessionId && rt.sessionId) {
    await waitForStreamEnd(rt.sessionId)
    if (runtime !== rt) {
      return false
    }
    sessionId = sendTextMessage(rt.sessionId, text, overrides)
  }
  if (!sessionId) {
    patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
    showToast({ key: 'voiceCallReplyFailed', type: 'error' })
    return false
  }
  rt.sessionId = sessionId
  rt.ttsErrorShown = false
  rt.assistantActive = true
  setThreshold(rt, true)
  patch(rt, {
    sessionId,
    phase: 'thinking',
    userText: text,
    assistantText: '',
  })
  const operation = rt.operation
  const speaker = createSpeaker({
    apiKey,
    voice: rt.voice,
    onStart: () => {
      if (runtime !== rt || rt.operation !== operation) {
        return
      }
      patch(rt, { phase: 'speaking' })
      haptic('receive')
    },
    onError: () => {
      if (runtime === rt && !rt.ttsErrorShown) {
        rt.ttsErrorShown = true
        showToast({ key: 'voiceCallTtsFailed', type: 'error' })
      }
    },
  })
  rt.speaker = speaker
  followReply(rt, sessionId)
  return true
}

/** 转写并依次处理排队中的用户片段 */
const processQueue = async (rt: Runtime) => {
  if (rt.processing || runtime !== rt) {
    return
  }
  rt.processing = true
  try {
    while (rt.pending.length > 0 && runtime === rt) {
      // 用户在上一条回答期间又说了话：先打断，再处理新片段
      if (rt.assistantActive) {
        interruptAssistant(rt)
      }
      const audio = rt.pending.shift()
      if (!audio) {
        continue
      }
      const operation = ++rt.operation
      patch(rt, { phase: 'transcribing' })
      const controller = new AbortController()
      rt.controller = controller
      try {
        const text = await transcribe(useSettings.getState().apiKey ?? '', audio, controller.signal)
        if (runtime !== rt || rt.operation !== operation || controller.signal.aborted) {
          continue
        }
        if (!text.trim()) {
          patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
          showToast({ key: 'voiceCallAsrEmpty' })
          haptic('warning')
          continue
        }
        haptic('success')
        patch(rt, { userText: text.trim(), phase: 'thinking' })
        await sendTurn(rt, text.trim())
      } catch {
        if (runtime === rt && rt.operation === operation) {
          patch(rt, { phase: rt.micEnabled ? 'listening' : 'idle' })
          haptic('error')
          showToast({ key: 'voiceCallAsrFailed', type: 'error' })
        }
      } finally {
        if (runtime === rt && rt.controller === controller) {
          rt.controller = null
        }
      }
    }
  } finally {
    rt.processing = false
  }
}

/** 麦克风开关：关闭时释放音轨；打开时重新获取 */
export const toggleVoiceCallMic = async () => {
  const rt = runtime
  if (!rt || !rt.recorder) {
    return
  }
  haptic('select')
  if (rt.micEnabled) {
    rt.micEnabled = false
    await rt.recorder.setEnabled(false)
    patch(rt, {
      micEnabled: false,
      phase: rt.assistantActive ? useVoiceCall.getState().phase : 'idle',
      level: 0,
    })
    return
  }
  const enabled = await rt.recorder.setEnabled(true)
  if (runtime !== rt) {
    return
  }
  rt.micEnabled = enabled
  setThreshold(rt, rt.assistantActive)
  patch(rt, {
    micEnabled: enabled,
    phase: enabled ? (rt.assistantActive ? useVoiceCall.getState().phase : 'listening') : 'idle',
  })
}

export const setVoiceCallVoice = (voice: TtsVoice) => {
  const rt = runtime
  if (!rt) {
    return
  }
  haptic('select')
  rt.voice = voice
  patch(rt, { voice })
  // 与全局朗读音色保持一致，下次通话继续使用
  setTtsVoice(voice)
}

export const setVoiceCallSearch = (enabled: boolean) => {
  const rt = runtime
  if (!rt) {
    return
  }
  haptic('tap')
  rt.searchEnabled = enabled
  patch(rt, { searchEnabled: enabled })
}

export const setVoiceCallScenario = (scenario: VoiceScenarioId) => {
  const rt = runtime
  if (!rt) {
    return
  }
  haptic('select')
  rt.scenario = scenario
  patch(rt, { scenario })
}

/** 文字模式：页面以转录为主，语音球退到背景 */
export const toggleVoiceCallTextMode = () => {
  haptic('tap')
  useVoiceCall.setState({ textMode: !useVoiceCall.getState().textMode })
}
