import clsx from 'clsx'
import type { CSSProperties } from 'react'
import type { TtsVoice } from '../../services/api/speech.js'
import type { VoiceCallPhase } from '../../voice/callStore.js'
import styles from './VoiceSphere.module.css'

/**
 * 语音通话的流体球：
 * - 外层光晕随状态呼吸/旋转，内部三层模糊墨团持续流动；
 * - 音色映射两套配色（stella 蓝白 / tide 青蓝），与 TTS 音色一致；
 * - level 驱动轻微缩放与亮度，不依赖 canvas。
 */
export const VoiceSphere = ({
  phase,
  voice,
  level,
  className,
}: {
  phase: VoiceCallPhase
  voice: TtsVoice
  level: number
  className?: string
}) => (
  <div
    className={clsx(styles.wrap, styles[voice], styles[phase], className)}
    style={{ '--level': String(Math.max(0, Math.min(1, level))) } as CSSProperties}
    aria-hidden
  >
    <span className={styles.halo} />
    <div className={styles.sphere}>
      <span className={styles.fluidA} />
      <span className={styles.fluidB} />
      <span className={styles.fluidC} />
      <span className={styles.mist} />
      <span className={styles.rim} />
    </div>
  </div>
)
