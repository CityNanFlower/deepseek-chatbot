import clsx from 'clsx'
import { useEffect, useId, useRef, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { pushEscLayer } from '../../app/shortcuts.js'
import { useTranslate } from '../../i18n/index.js'
import { IconCloseOutline16 } from './icons.js'
import { IconButton } from './IconButton.js'
import { usePresence } from './usePresence.js'
import styles from './Modal.module.css'

/** 遮罩 + 居中卡片，Esc / 点遮罩关闭；open=false 时播放退出动画后卸载 */
export const Modal = ({
  open = true,
  title,
  children,
  footer,
  closable = false,
  className,
  mainClassName,
  onClose,
  onEscape,
}: {
  open?: boolean
  title: ReactNode
  children?: ReactNode
  footer?: ReactNode
  /** 标题栏右侧显示关闭按钮 */
  closable?: boolean
  className?: string
  /** 内容区的 class */
  mainClassName?: string
  onClose: () => void
  /**
   * Esc 处理；缺省 = onClose。设置弹窗用它实现「Esc 与返回键同一套层级」
   * （先退编辑器/子页，最后才关闭设置）。
   */
  onEscape?: () => void
}) => {
  const t = useTranslate()
  const titleId = useId()
  const { mounted, exiting } = usePresence(open, 180)
  const onCloseRef = useRef(onClose)
  onCloseRef.current = onClose
  const onEscapeRef = useRef(onEscape)
  onEscapeRef.current = onEscape
  useEffect(() => {
    if (!open) {
      return
    }
    // Esc 与双端返回键同一套层级：设置弹窗传入 onEscape 做分层返回，其余弹窗 Esc = 关闭
    return pushEscLayer(() => {
      const handler = onEscapeRef.current
      if (handler) {
        handler()
      } else {
        onCloseRef.current()
      }
      return true
    })
  }, [open])

  if (!mounted) {
    return null
  }
  return createPortal(
    <div
      className={clsx(styles.overlay, exiting ? styles.overlayExit : styles.overlayEnter)}
      onMouseDown={(event) => event.target === event.currentTarget && onClose()}
    >
      <div
        className={clsx(
          styles.content,
          exiting ? styles.contentExit : styles.contentEnter,
          className
        )}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
      >
        <div className={styles.header}>
          <div id={titleId} className={styles.title}>
            {title}
          </div>
          {closable ? (
            <IconButton
              className={styles.close}
              tone="primary"
              icon={<IconCloseOutline16 />}
              aria-label={t('close')}
              onClick={onClose}
            />
          ) : null}
        </div>
        {children ? <div className={clsx(styles.main, mainClassName)}>{children}</div> : null}
        {footer ? <div className={styles.footer}>{footer}</div> : null}
      </div>
    </div>,
    document.body
  )
}
