import { useCallback, useEffect, useRef, useState, type PointerEvent, type WheelEvent } from 'react'
import { createPortal } from 'react-dom'
import { useTranslate } from '../../i18n/index.js'
import { IconCloseOutline16 } from '../base/icons.js'
import styles from './ImageLightbox.module.css'

const MIN_SCALE = 1
const MAX_SCALE = 4

type Transform = { scale: number; x: number; y: number }

const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value))

/**
 * 全屏图片预览（对齐 App）：滚轮/双指缩放 1–4×、拖动平移、双击复位、
 * 点背景或 Esc 关闭。用 portal 挂到 body，避免被消息列表/输入区的 overflow 裁切。
 */
export const ImageLightbox = ({
  src,
  alt,
  onClose,
}: {
  src: string
  alt: string
  onClose: () => void
}) => {
  const t = useTranslate()
  const [transform, setTransform] = useState<Transform>({ scale: 1, x: 0, y: 0 })
  const pointers = useRef(new Map<number, { x: number; y: number }>())
  const pinch = useRef<{ distance: number; scale: number } | null>(null)
  const drag = useRef<{ x: number; y: number; tx: number; ty: number } | null>(null)

  const reset = useCallback(() => setTransform({ scale: 1, x: 0, y: 0 }), [])

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.stopPropagation()
        onClose()
      }
    }
    window.addEventListener('keydown', onKeyDown, true)
    return () => window.removeEventListener('keydown', onKeyDown, true)
  }, [onClose])

  const onWheel = (event: WheelEvent<HTMLDivElement>) => {
    event.preventDefault()
    const next = clamp(transform.scale * (event.deltaY < 0 ? 1.12 : 1 / 1.12), MIN_SCALE, MAX_SCALE)
    setTransform((current) => (next === 1 ? { scale: 1, x: 0, y: 0 } : { ...current, scale: next }))
  }

  const onPointerDown = (event: PointerEvent<HTMLDivElement>) => {
    event.currentTarget.setPointerCapture(event.pointerId)
    pointers.current.set(event.pointerId, { x: event.clientX, y: event.clientY })
    if (pointers.current.size === 2) {
      const [a, b] = [...pointers.current.values()]
      pinch.current = { distance: Math.hypot(a.x - b.x, a.y - b.y), scale: transform.scale }
      drag.current = null
    } else if (transform.scale > 1) {
      drag.current = { x: event.clientX, y: event.clientY, tx: transform.x, ty: transform.y }
    }
  }

  const onPointerMove = (event: PointerEvent<HTMLDivElement>) => {
    if (!pointers.current.has(event.pointerId)) {
      return
    }
    pointers.current.set(event.pointerId, { x: event.clientX, y: event.clientY })
    if (pinch.current && pointers.current.size === 2) {
      const [a, b] = [...pointers.current.values()]
      const distance = Math.hypot(a.x - b.x, a.y - b.y)
      const scale = clamp(
        pinch.current.scale * (distance / Math.max(1, pinch.current.distance)),
        MIN_SCALE,
        MAX_SCALE
      )
      setTransform((current) => (scale === 1 ? { scale: 1, x: 0, y: 0 } : { ...current, scale }))
      return
    }
    if (drag.current) {
      const start = drag.current
      setTransform((current) => ({
        ...current,
        x: start.tx + (event.clientX - start.x),
        y: start.ty + (event.clientY - start.y),
      }))
    }
  }

  const onPointerUp = (event: PointerEvent<HTMLDivElement>) => {
    pointers.current.delete(event.pointerId)
    if (pointers.current.size < 2) {
      pinch.current = null
    }
    if (pointers.current.size === 0) {
      drag.current = null
    }
  }

  return createPortal(
    <div
      className={styles.overlay}
      role="dialog"
      aria-modal="true"
      aria-label={alt}
      onClick={onClose}
      onWheel={onWheel}
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={onPointerUp}
      onPointerCancel={onPointerUp}
    >
      <button
        type="button"
        className={styles.close}
        aria-label={t('close')}
        onClick={(event) => {
          event.stopPropagation()
          onClose()
        }}
      >
        <IconCloseOutline16 />
      </button>
      <img
        className={styles.image}
        src={src}
        alt={alt}
        draggable={false}
        style={{
          transform: `translate3d(${transform.x}px, ${transform.y}px, 0) scale(${transform.scale})`,
          cursor: transform.scale > 1 ? 'grab' : 'zoom-in',
        }}
        onClick={(event) => event.stopPropagation()}
        onDoubleClick={reset}
      />
    </div>,
    document.body
  )
}
