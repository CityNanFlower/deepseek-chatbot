import type { CSSProperties } from 'react'
import clsx from 'clsx'
import { useTranslate } from '../../i18n/index.js'
import { Spectrum } from './Spectrum.js'
import styles from './HoldOverlay.module.css'

/** 按住说话录音遮罩：蓝色流体扩散 + 松手发送 / 上滑取消提示 + 白色声纹 */
export const HoldOverlay = ({
  armed,
  getAnalyser,
}: {
  armed: boolean
  getAnalyser: () => AnalyserNode | null
}) => {
  const t = useTranslate()
  return (
    <div className={clsx(styles.overlay, armed && styles.armed)} aria-hidden>
      <div className={styles.fluid} />
      <div className={styles.fluidRed} />
      <div className={styles.blobA} />
      <div className={styles.blobB} />
      <div className={styles.blobC} />
      <div className={styles.sheen} />
      <div className={styles.hint}>
        {armed ? t('voiceHoldCancelHint') : t('voiceHoldReleaseHint')}
      </div>
      <div className={styles.spectrumSlot} style={{ '--spectrum-offset': '0px' } as CSSProperties}>
        <Spectrum getAnalyser={getAnalyser} light />
      </div>
    </div>
  )
}
