import { synthesize, TTS_SAMPLE_RATE, type TtsVoice } from '../services/api/speech.js'

/**
 * 语音通话的流式朗读器：
 * - 回答文本边到达边按句切分，逐句请求 TTS（HTTP PCM 流）；
 * - 每句音频到达后立即排程到 AudioContext，句与句之间按时间轴连续播放；
 * - 代码块不朗读（TTS 也会过滤，但这里提前跳过，避免句读切进代码）；
 * - stop() 用于打断（barge-in）。
 */

type SpeakerOptions = {
  apiKey: string
  voice: TtsVoice
  /** 第一段音频开始播放 */
  onStart: () => void
  /** 单句合成失败；后续句子继续尝试 */
  onError: (error: unknown) => void
}

export type CallSpeaker = {
  /** 追加/更新完整回答文本（流式） */
  pushText: (text: string) => void
  /** 回答结束：朗读剩余文本，播放完毕后 resolve */
  finish: () => Promise<void>
  /** 打断并释放音频资源 */
  stop: () => void
}

/** 单句最大长度：过长会拉高首包等待，按停顿点切开 */
const MAX_SENTENCE_LENGTH = 120
const SENTENCE_END = '。！？!?；;…'
/** 首句多留一点缓冲，减少网络抖动造成的断续 */
const START_DELAY = 0.08

const toFloat32 = (bytes: Uint8Array) => {
  const samples = new Float32Array(bytes.length >> 1)
  const view = new DataView(bytes.buffer, bytes.byteOffset, samples.length * 2)
  for (let index = 0; index < samples.length; index += 1) {
    samples[index] = view.getInt16(index * 2, true) / 0x8000
  }
  return samples
}

const isSpeakable = (text: string) => /[\p{L}\p{N}]/u.test(text)

/**
 * 共用 AudioContext：必须在用户手势（打开通话）里创建/恢复，
 * 否则后续异步到达的 TTS 音频会被浏览器自动播放策略挂起。
 */
let sharedContext: AudioContext | null = null

export const primeVoiceAudio = () => {
  if (sharedContext) {
    void sharedContext.resume().catch(() => {})
    return
  }
  try {
    sharedContext = new AudioContext({ sampleRate: TTS_SAMPLE_RATE })
    void sharedContext.resume().catch(() => {})
  } catch {
    // 极少数浏览器禁用 Web Audio；通话流程继续，只是播放不了 TTS。
    sharedContext = null
  }
}

export const closeVoiceAudio = () => {
  const context = sharedContext
  sharedContext = null
  void context?.close().catch(() => {})
}

export const createSpeaker = ({ apiKey, voice, onStart, onError }: SpeakerOptions): CallSpeaker => {
  let fullText = ''
  let processed = 0
  let inCodeFence = false
  let queue: string[] = []
  let pumping = false
  let ended = false
  let stopped = false
  let completed = false
  let started = false
  let nextTime = 0
  const sources = new Set<AudioBufferSourceNode>()
  const controller = new AbortController()
  let finishResolve: (() => void) | null = null
  let finishReject: ((error: unknown) => void) | null = null

  const complete = () => {
    if (completed) {
      return
    }
    completed = true
    const resolve = finishResolve
    finishResolve = null
    finishReject = null
    resolve?.()
  }

  const maybeComplete = () => {
    if (!ended || pumping || queue.length > 0 || completed) {
      return
    }
    if (sources.size === 0) {
      complete()
    }
  }

  const getContext = () => {
    if (!sharedContext) {
      primeVoiceAudio()
    }
    // primeVoiceAudio 同步创建上下文；仍为空说明浏览器不支持。
    if (!sharedContext) {
      throw new Error('AudioContext unavailable')
    }
    return sharedContext
  }

  /** 排程一段裸 PCM；返回是否排入了音频 */
  const schedule = (bytes: Uint8Array, rest: Uint8Array) => {
    const audio = getContext()
    const all = new Uint8Array(rest.length + bytes.length)
    all.set(rest)
    all.set(bytes, rest.length)
    const samples = toFloat32(all)
    const leftover = all.slice(samples.length * 2)
    if (samples.length === 0) {
      return leftover
    }
    const buffer = audio.createBuffer(1, samples.length, TTS_SAMPLE_RATE)
    buffer.copyToChannel(samples, 0)
    const source = audio.createBufferSource()
    source.buffer = buffer
    source.connect(audio.destination)
    nextTime = Math.max(nextTime, audio.currentTime + (started ? 0.02 : START_DELAY))
    source.start(nextTime)
    nextTime += buffer.duration
    sources.add(source)
    source.onended = () => {
      sources.delete(source)
      maybeComplete()
    }
    if (!started) {
      started = true
      onStart()
    }
    return leftover
  }

  const speakSentence = async (sentence: string) => {
    let rest = new Uint8Array(0)
    try {
      const stream = await synthesize(apiKey, sentence, voice, controller.signal)
      const reader = stream.getReader()
      controller.signal.addEventListener('abort', () => void reader.cancel().catch(() => {}), {
        once: true,
      })
      for (;;) {
        const { done, value } = await reader.read()
        if (done || stopped) {
          break
        }
        rest = schedule(value, rest)
      }
    } catch (error) {
      if (!controller.signal.aborted) {
        onError(error)
      }
    }
  }

  const pump = async () => {
    if (pumping || stopped) {
      return
    }
    pumping = true
    try {
      while (queue.length > 0 && !stopped) {
        const sentence = queue.shift()
        if (!sentence) {
          continue
        }
        await speakSentence(sentence)
      }
    } finally {
      pumping = false
      maybeComplete()
    }
  }

  /**
   * 从 fullText 的 processed 位置向后扫描，抽出完整句子；
   * 未结束的尾句留在 processed 之后，等下一次追加再处理。
   */
  const takeSentences = (final: boolean) => {
    const segments: string[] = []
    let start = processed
    let index = processed
    while (index < fullText.length) {
      if (inCodeFence) {
        const close = fullText.indexOf('```', index)
        if (close === -1) {
          processed = start
          return segments
        }
        inCodeFence = false
        index = close + 3
        start = index
        continue
      }
      if (fullText.startsWith('```', index)) {
        const before = fullText.slice(start, index)
        if (isSpeakable(before)) {
          segments.push(before)
        }
        inCodeFence = true
        index += 3
        start = index
        continue
      }
      const char = fullText[index]
      const sentenceEnd = SENTENCE_END.includes(char)
      const paragraphEnd = char === '\n' && fullText[index + 1] === '\n'
      const tooLong = index + 1 - start >= MAX_SENTENCE_LENGTH
      if (sentenceEnd || paragraphEnd || tooLong) {
        let cut = index + 1
        if (tooLong && !sentenceEnd && !paragraphEnd) {
          // 超长句优先在停顿标点处切开，避免读半句
          const pause = fullText.lastIndexOf('，', index)
          const pause2 = fullText.lastIndexOf('、', index)
          const best = Math.max(pause, pause2)
          if (best > start) {
            cut = best + 1
          }
        }
        const piece = fullText.slice(start, cut)
        if (isSpeakable(piece)) {
          segments.push(piece)
        }
        start = cut
        index = cut
        continue
      }
      index += 1
    }
    if (final) {
      const piece = fullText.slice(start)
      if (!inCodeFence && isSpeakable(piece)) {
        segments.push(piece)
      }
      processed = fullText.length
    } else {
      processed = start
    }
    return segments
  }

  const enqueue = (segments: string[]) => {
    for (const segment of segments) {
      const text = segment.trim()
      if (text) {
        queue.push(text)
      }
    }
  }

  return {
    pushText: (text) => {
      if (stopped) {
        return
      }
      fullText = text
      enqueue(takeSentences(false))
      void pump()
    },
    finish: () => {
      if (stopped || completed) {
        return Promise.resolve()
      }
      enqueue(takeSentences(true))
      ended = true
      void pump()
      maybeComplete()
      if (completed) {
        return Promise.resolve()
      }
      return new Promise<void>((resolve, reject) => {
        finishResolve = resolve
        finishReject = reject
      })
    },
    stop: () => {
      if (stopped) {
        return
      }
      stopped = true
      controller.abort()
      queue = []
      for (const source of sources) {
        try {
          source.stop()
        } catch {
          // 已结束的源无需再停。
        }
      }
      sources.clear()
      const reject = finishReject
      finishReject = null
      finishResolve = null
      complete()
      reject?.(new Error('Voice playback stopped'))
    },
  }
}
