import { useState } from 'react'
import clsx from 'clsx'
import styles from './WhaleMark.module.css'

/** 不对称鲸尾：左鳍立起、右鳍横展、尾茎下垂，与应用图标同一轮廓；分享卡片复用同一路径 */
export const FLUKE =
  'M18.5 13.5 C25 18.5 30 23.5 32.25 29 C34.5 26.5 37 25.6 40 25.6 C45 25.6 49.5 25.8 52.25 26.5 C51 30 47 33.5 42.5 35.25 C39 36.2 35.6 36 32.25 37.5 C32.5 40.5 32.75 43 32.75 45.25 L26 43 C26.5 40 26.5 37.5 25 32.75 C22 29.5 18.75 28 16.5 22 C15.5 18.5 16.5 16 18.5 13.5 Z'
export const WAVE = 'M11 46 C17 42 24 43 31 45.5 C38 48 46 47 52.25 44'

/** 鲸鱼标记：默认 56px，size 以 px 覆盖；桌面悬浮摆尾、触屏点按摆尾；still 关闭上下浮动 */
export const WhaleMark = ({ size, still = false }: { size?: number; still?: boolean }) => {
  const [wagKey, setWagKey] = useState(0)
  return (
    <svg
      className={clsx(styles.mark, still && styles.still)}
      style={size === undefined ? undefined : { fontSize: size }}
      viewBox="0 0 64 64"
      aria-hidden="true"
      focusable="false"
      onPointerDown={(event) => {
        if (event.pointerType !== 'mouse') {
          setWagKey((key) => key + 1)
        }
      }}
    >
      <g key={wagKey} className={clsx(styles.tail, wagKey > 0 && styles.tailWag)}>
        <path d={FLUKE} fill="currentColor" />
      </g>
      <path
        className={styles.wave}
        d={WAVE}
        fill="none"
        stroke="currentColor"
        strokeWidth={2.6}
        strokeLinecap="round"
      />
    </svg>
  )
}
