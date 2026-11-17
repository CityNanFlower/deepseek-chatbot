import { encodeWav, VOICE_SAMPLE_RATE } from './wav.js'

/**
 * 语音通话的连续录音 + VAD（实时通话模式）：
 * - 只获取一次麦克风，持续监听；检测到一段话结束（静音）就产出一个 WAV 片段交给 ASR；
 * - 回答播放期间保持监听，用户开口即可触发 barge-in（由 onSpeechStart 通知）；
 * - 关闭麦克风时释放音轨（不偷偷录音），重新打开时重新获取；
 * - 预录 320ms 缓冲，避免把第一个字切掉。
 */

const BUFFER_SIZE = 4096
const PREROLL_MS = 320
const MIN_SPEECH_MS = 300
const SILENCE_MS = 900
const MAX_UTTERANCE_MS = 30_000
/** 默认说话阈值（归一化 RMS）；播放回答时由调用方调高以减少回声误触发 */
const SPEECH_RMS = 0.022

export type ContinuousRecorderOptions = {
  /** 一段话结束（静音断句）后产出 WAV */
  onUtterance: (audio: Blob) => void
  /** 检测到用户开口（每个片段最多一次）；用于打断回答 */
  onSpeechStart?: () => void
  /** 实时音量，用于 UI 波纹 */
  onLevel?: (level: number) => void
  onError?: (error: unknown) => void
}

export type ContinuousRecorder = {
  /** 开/关麦克风；返回最终状态（权限失败时 false） */
  setEnabled: (enabled: boolean) => Promise<boolean>
  /** 播放回答时调高阈值，避免把 TTS 当成用户说话 */
  setThreshold: (value: number) => void
  /** 当前是否在监听 */
  readonly enabled: boolean
  /** 释放麦克风 */
  stop: () => void
}

const nowMs = () => Date.now()

export const startContinuousRecorder = async (
  options: ContinuousRecorderOptions
): Promise<ContinuousRecorder> => {
  let enabled = false
  let stream: MediaStream | null = null
  let context: AudioContext | null = null
  let source: MediaStreamAudioSourceNode | null = null
  let processor: ScriptProcessorNode | null = null
  let mute: GainNode | null = null
  let acquiring: Promise<boolean> | null = null
  let threshold = SPEECH_RMS
  let generation = 0

  let speaking = false
  let chunks: Float32Array[] = []
  let length = 0
  let preroll: Float32Array[] = []
  let prerollLength = 0
  let speechStartedAt = 0
  let lastVoiceAt = 0
  let ignoreStartUntil = 0

  const resetUtterance = () => {
    speaking = false
    chunks = []
    length = 0
    preroll = []
    prerollLength = 0
    speechStartedAt = 0
    lastVoiceAt = 0
  }

  const release = () => {
    if (processor) {
      processor.onaudioprocess = null
    }
    for (const node of [processor, mute, source]) {
      try {
        node?.disconnect()
      } catch {
        // 单个节点断开失败不能阻止麦克风释放。
      }
    }
    processor = null
    mute = null
    source = null
    for (const track of stream?.getTracks() ?? []) {
      track.stop()
    }
    stream = null
    if (context) {
      const closing = context
      context = null
      void closing.close().catch(() => {})
    }
    resetUtterance()
  }

  const finalize = () => {
    const speakMs = Math.max(0, lastVoiceAt - speechStartedAt)
    if (speakMs >= MIN_SPEECH_MS && length > 0) {
      options.onUtterance(encodeWav(chunks, length))
    }
    resetUtterance()
  }

  const pushPreroll = (chunk: Float32Array) => {
    preroll.push(chunk)
    prerollLength += chunk.length
    const keep = Math.ceil((PREROLL_MS / 1000) * VOICE_SAMPLE_RATE)
    while (prerollLength > keep && preroll.length > 1) {
      const removed = preroll.shift()
      prerollLength -= removed?.length ?? 0
    }
  }

  const onAudio = (event: AudioProcessingEvent) => {
    if (!enabled) {
      return
    }
    const input = event.inputBuffer.getChannelData(0)
    const chunk = new Float32Array(input)
    let sum = 0
    for (const value of chunk) {
      sum += value * value
    }
    const level = Math.sqrt(sum / chunk.length)
    options.onLevel?.(level)
    const time = nowMs()

    if (level >= threshold) {
      lastVoiceAt = time
      if (!speaking) {
        speaking = true
        speechStartedAt = time
        chunks = [...preroll]
        length = prerollLength
        preroll = []
        prerollLength = 0
        if (time >= ignoreStartUntil) {
          options.onSpeechStart?.()
        }
      }
      chunks.push(chunk)
      length += chunk.length
    } else if (speaking) {
      chunks.push(chunk)
      length += chunk.length
    } else {
      pushPreroll(chunk)
    }

    if (speaking) {
      const duration = (length / VOICE_SAMPLE_RATE) * 1000
      if (time - lastVoiceAt >= SILENCE_MS || duration >= MAX_UTTERANCE_MS) {
        finalize()
      }
    }
  }

  const acquire = async (): Promise<boolean> => {
    if (enabled) {
      return true
    }
    if (acquiring) {
      return acquiring
    }
    acquiring = (async () => {
      const current = ++generation
      try {
        const media = await navigator.mediaDevices.getUserMedia({
          audio: {
            channelCount: 1,
            echoCancellation: true,
            noiseSuppression: true,
            autoGainControl: true,
          },
        })
        if (generation !== current) {
          for (const track of media.getTracks()) {
            track.stop()
          }
          return false
        }
        const audio = new AudioContext({ sampleRate: VOICE_SAMPLE_RATE })
        const mediaSource = audio.createMediaStreamSource(media)
        const analyser = audio.createAnalyser()
        analyser.fftSize = 512
        const node = audio.createScriptProcessor(BUFFER_SIZE, 1, 1)
        const silent = audio.createGain()
        silent.gain.value = 0
        mediaSource.connect(analyser)
        analyser.connect(node)
        node.connect(silent)
        silent.connect(audio.destination)
        node.onaudioprocess = onAudio
        if (audio.state === 'suspended') {
          void audio.resume().catch(() => {})
        }
        stream = media
        context = audio
        source = mediaSource
        processor = node
        mute = silent
        enabled = true
        resetUtterance()
        // 播放回答时不要把开头当成 barge-in
        ignoreStartUntil = nowMs() + 100
        return true
      } catch (error) {
        release()
        enabled = false
        options.onError?.(error)
        return false
      } finally {
        acquiring = null
      }
    })()
    return acquiring
  }

  return {
    setEnabled: async (next) => {
      if (next) {
        return acquire()
      }
      enabled = false
      generation += 1
      release()
      return false
    },
    setThreshold: (value) => {
      threshold = value
    },
    get enabled() {
      return enabled
    },
    stop: () => {
      enabled = false
      generation += 1
      release()
    },
  }
}
