import { useEffect, useRef, useState, type PointerEvent as ReactPointerEvent } from 'react'
import clsx from 'clsx'
import { useTranslate } from '../../i18n/index.js'
import { setTtsVoice, type TtsVoice } from '../../services/settings.js'
import { Modal } from '../base/Modal.js'
import styles from './VoiceDrawer.module.css'

/** 预录问候音频（官方 TTS 生成，位于 public/voice/），滑动切换音色时试听 */
const INTROS: Record<TtsVoice, string> = {
  stella: 'voice/stella-intro.wav',
  tide: 'voice/tide-intro.wav',
}

/** 墨水流体各股参数：不同速度倍率/幅度/旋转 → 多股变化感 */
const LAYER_TUNING = [
  { speed: 1, ampX: 22, ampY: 16, scaleAmp: 0.32, rot: 12 },
  { speed: 1.5, ampX: 30, ampY: 11, scaleAmp: 0.24, rot: -10 },
  { speed: 0.62, ampX: 16, ampY: 21, scaleAmp: 0.36, rot: 7 },
]

/** 朗读音色抽屉：官方样式 bottom sheet——流体胶囊连续变速漂移 + 拖动切换（渐进加速/减速）+ 试听 */
export const VoiceDrawer = ({
  value,
  onCancel,
  onConfirm,
}: {
  value: TtsVoice
  onCancel: () => void
  onConfirm: (voice: TtsVoice) => void
}) => {
  const t = useTranslate()
  const [voice, setVoice] = useState<TtsVoice>(value)
  const [drag, setDrag] = useState(0)
  const [dragging, setDragging] = useState(false)
  const startX = useRef(0)
  const lastX = useRef(0)
  const lastTs = useRef(0)
  const heldStart = useRef(0)
  const swapped = useRef(false)
  const draggingRef = useRef(false)

  // 试听音频：切换音色时先停上一条
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const stopIntro = () => {
    audioRef.current?.pause()
    audioRef.current = null
  }
  const playIntro = (next: TtsVoice) => {
    stopIntro()
    const audio = new Audio(INTROS[next])
    audioRef.current = audio
    void audio.play().catch(() => {
      // 自动播放被拦截时静默忽略
    })
  }
  useEffect(() => stopIntro, [])

  // 墨水流体：三层 rAF 连续驱动（不同速度倍率与相位 → 多股变化感），
  // 拖动时随距离渐进加速，切换/松手后逐渐减速
  const layerRefs = useRef<(HTMLDivElement | null)[]>([])
  const speedRef = useRef(0)
  const phaseRef = useRef(0)
  const lastTsRef = useRef(0)
  useEffect(() => {
    let raf = 0
    const tick = (ts: number) => {
      const dt = Math.min(48, ts - (lastTsRef.current || ts)) / 1000
      lastTsRef.current = ts
      // 切换完成或松手后：速度逐渐衰减；拖动中的速度由 pointermove 渐进设定
      if (!draggingRef.current || swapped.current) {
        speedRef.current = Math.max(0, speedRef.current - dt * 0.6)
      } else {
        // 按住不动也渐进加速：随按住时长爬升到一半
        const hold = Math.min(0.55, ((performance.now() - heldStart.current) / 900) * 0.55)
        speedRef.current = Math.max(speedRef.current, hold)
      }
      phaseRef.current += (0.22 + speedRef.current * 3) * dt
      layerRefs.current.forEach((layer, index) => {
        if (!layer) {
          return
        }
        const tune = LAYER_TUNING[index] ?? LAYER_TUNING[0]
        const t = phaseRef.current * tune.speed + index * 2.1
        const scale = 1 + Math.sin(t * 1.6) * tune.scaleAmp + speedRef.current * 0.12
        layer.style.transform = `translate(${Math.sin(t) * tune.ampX - 4}%, ${Math.cos(t * 0.8) * tune.ampY - 3}%) scale(${scale}) rotate(${Math.sin(t * 0.5) * tune.rot}deg)`
      })
      raf = requestAnimationFrame(tick)
    }
    raf = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(raf)
  }, [])

  const onPointerDown = (event: ReactPointerEvent) => {
    if (event.pointerType === 'mouse' && event.button !== 0) {
      return
    }
    startX.current = event.clientX
    lastX.current = event.clientX
    lastTs.current = performance.now()
    heldStart.current = performance.now()
    swapped.current = false
    draggingRef.current = true
    setDragging(true)
    event.currentTarget.setPointerCapture?.(event.pointerId)
  }

  const onPointerMove = (event: ReactPointerEvent) => {
    if (!draggingRef.current) {
      return
    }
    const now = performance.now()
    const dx = event.clientX - startX.current
    setDrag(dx)
    if (swapped.current) {
      return
    }
    // 滚动速度（px/ms）归一：滚得快流体变化激烈，慢则变化小
    const dt = Math.max(8, now - lastTs.current)
    const velocity = Math.abs(event.clientX - lastX.current) / dt
    lastX.current = event.clientX
    lastTs.current = now
    const distFactor = Math.min(1, (Math.abs(dx) / (screenWidth / 2)) * 1.2)
    const velFactor = Math.min(1, velocity / 1.2)
    speedRef.current = Math.max(speedRef.current, Math.max(distFactor, velFactor))
    if (Math.abs(dx) > screenWidth / 2 + 20) {
      const next: TtsVoice = voice === 'stella' ? 'tide' : 'stella'
      setVoice(next)
      playIntro(next)
      swapped.current = true
      speedRef.current = 1
      // 位置连续轮盘：新名接住对侧名此刻的屏内位置继续滑入（不跳回中心）
      const dirNow = dx < 0 ? 1 : -1
      const wrapped = dx + dirNow * wrapWidth
      startX.current = event.clientX - wrapped
      setDrag(wrapped)
    }
  }

  const endDrag = () => {
    draggingRef.current = false
    setDragging(false)
    setDrag(0)
  }

  const nameKey = voice === 'stella' ? 'voiceStellaName' : 'voiceTideName'
  const descKey = voice === 'stella' ? 'voiceStellaDesc' : 'voiceTideDesc'
  // 轮盘名称：拖动时当前名向拖向滑出淡出，对侧名从反方向滑入淡入（进度 p=|drag|/阈值）
  const otherVoice: TtsVoice = voice === 'stella' ? 'tide' : 'stella'
  const otherNameKey = otherVoice === 'stella' ? 'voiceStellaName' : 'voiceTideName'
  // 轮盘 1:1 跟手：当前名随手指横移，完全滑出屏幕边缘（半屏+名宽）才切换，
  // 对侧名始终保持在「当前名 ± 屏宽」处，从屏幕外对称滑入，贯穿全屏
  const screenWidth = typeof window === 'undefined' ? 390 : window.innerWidth
  // 对侧名偏移略小于屏宽：临界前两组在屏幕左右缘各半裁可见（对齐官方）
  const wrapWidth = screenWidth * 0.92
  const dir = drag < 0 ? 1 : -1 // 左拖：对侧名从右侧屏外进入
  const currentStyle = {
    transform: `translateX(${drag}px)`,
  }
  const otherStyle = {
    transform: `translateX(${drag + dir * wrapWidth}px)`,
  }

  return (
    <Modal
      className={styles.drawer}
      mainClassName={styles.drawerMain}
      title={<span className={styles.drawerTitle}>{t('settingsTtsVoice')}</span>}
      closable
      onClose={onCancel}
    >
      <div
        className={clsx(styles.stage, dragging && styles.stageDragging)}
        style={{ '--drag': `${drag * 0.4}px` } as React.CSSProperties}
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={endDrag}
        onPointerCancel={endDrag}
      >
        <div className={styles.blob} data-voice={voice} aria-hidden>
          {(['A', 'B', 'C', 'FlowA', 'FlowB'] as const).map((layerName, index) => (
            <div
              key={layerName}
              ref={(el) => {
                layerRefs.current[index] = el
              }}
              className={clsx(styles.layer, styles[`layer${layerName}`])}
            />
          ))}
        </div>
        <div className={styles.stageContent}>
          <div className={styles.nameTrack}>
            <div className={styles.name} style={currentStyle}>
              {t(nameKey)}
            </div>
            <div className={clsx(styles.name, styles.nameOther)} style={otherStyle}>
              {t(otherNameKey)}
            </div>
          </div>
          <div className={styles.desc}>{t(descKey)}</div>
        </div>
        <div className={styles.dots}>
          {(['stella', 'tide'] as const).map((item) => (
            <span key={item} className={clsx(styles.dot, item === voice && styles.dotOn)} />
          ))}
        </div>
      </div>
      <button
        type="button"
        className={styles.confirm}
        onClick={() => {
          stopIntro()
          setTtsVoice(voice)
          onConfirm(voice)
        }}
      >
        {t('confirm')}
      </button>
    </Modal>
  )
}
