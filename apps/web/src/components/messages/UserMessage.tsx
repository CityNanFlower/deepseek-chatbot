import { useTranslate } from '../../i18n/index.js'
import clsx from 'clsx'
import { createPortal } from 'react-dom'
import { memo, useLayoutEffect, useRef, useState } from 'react'
import { useIsMobile } from '../../app/viewport.js'
import {
  IconCopyOutline16,
  IconEditOutline16,
  IconShareOutline16,
  IconTextSelectOutline16,
} from '../base/icons.js'
import { editMessage, retryUpload } from '../../services/chat/store.js'
import { haptic } from '../../services/haptics.js'
import { stopReadAloud } from '../../services/speech/readAloud.js'
import type { UserMessage as UserMessageType } from '../../services/chat/types.js'
import { copyText } from '../../utils/clipboard.js'
import { Button } from '../base/Button.js'
import { IconButton } from '../base/IconButton.js'
import { showToast } from '../base/toastState.js'
import { openShareSelect } from '../share/shareSelectState.js'
import { ensureApiKey } from '../settings/settingsDialogState.js'
import {
  BranchSwitcher,
  type MessageVersions,
  type SelectMessageVersion,
} from './BranchSwitcher.js'
import { MessageFile } from './MessageFile.js'
import { CopyButton } from './CopyButton.js'
import styles from './UserMessage.module.css'

export const UserMessage = memo(function UserMessage({
  sessionId,
  message,
  retryUploadId,
  isFirst,
  isLast,
  busy,
  versions,
  onSelectVersion,
  selecting = false,
}: {
  sessionId: string
  message: UserMessageType
  /** 回答因补传附件失败可重试时为该回答 id */
  retryUploadId: string | null
  isFirst: boolean
  isLast: boolean
  busy: boolean
  versions: MessageVersions
  onSelectVersion: SelectMessageVersion
  /** 分享选择态隐藏消息操作行 */
  selecting?: boolean
}) {
  const t = useTranslate()
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(message.content)
  const textareaRef = useRef<HTMLTextAreaElement>(null)
  const isMobile = useIsMobile()
  const canSend = !busy && (draft.trim() !== '' || message.files.length > 0)
  // 移动端长按气泡弹出四项菜单（复制/选择文本/修改/分享）；桌面保留行内两钮
  const [menu, setMenu] = useState<{ x: number; y: number } | null>(null)
  const bubbleRef = useRef<HTMLDivElement>(null)
  const pressTimer = useRef<number | null>(null)
  const pressStart = useRef<{ x: number; y: number } | null>(null)

  const clearPress = () => {
    if (pressTimer.current !== null) {
      clearTimeout(pressTimer.current)
      pressTimer.current = null
    }
  }

  const onBubblePointerDown = (event: React.PointerEvent) => {
    if (!isMobile || editing || selecting || event.pointerType === 'mouse') {
      return
    }
    pressStart.current = { x: event.clientX, y: event.clientY }
    clearPress()
    pressTimer.current = window.setTimeout(() => {
      pressTimer.current = null
      haptic('longPress')
      setLongPressMenu(event.clientX, event.clientY)
    }, 480)
  }

  const setLongPressMenu = (clientX: number, clientY: number) => {
    const menuWidth = 208
    const menuHeight = 4 * 52 + 8
    setMenu({
      x: Math.min(Math.max(clientX, menuWidth / 2 + 8), window.innerWidth - menuWidth / 2 - 8),
      y: Math.min(Math.max(clientY + 12, 8), window.innerHeight - menuHeight - 8),
    })
  }

  const onBubblePointerMove = (event: React.PointerEvent) => {
    if (pressTimer.current === null || !pressStart.current) {
      return
    }
    if (
      Math.abs(event.clientX - pressStart.current.x) > 10 ||
      Math.abs(event.clientY - pressStart.current.y) > 10
    ) {
      clearPress()
    }
  }

  const selectBubbleText = () => {
    const bubble = bubbleRef.current
    if (!bubble) {
      return
    }
    // 长按防误选对气泡禁了原生选择；菜单项里临时恢复并全选文本
    bubble.style.userSelect = 'text'
    const selection = window.getSelection()
    if (selection) {
      selection.removeAllRanges()
      selection.selectAllChildren(bubble)
    }
  }

  useLayoutEffect(() => {
    const textarea = textareaRef.current
    if (editing && textarea) {
      textarea.style.height = 'auto'
      textarea.style.height = `${Math.min(textarea.scrollHeight, 202)}px`
    }
  }, [editing, draft])

  const sendEdit = () => {
    if (canSend && ensureApiKey() && editMessage(sessionId, message.id, draft.trim())) {
      stopReadAloud()
      setEditing(false)
    }
  }

  return (
    <div className={clsx(styles.container, isFirst && styles.isFirst)} data-message-id={message.id}>
      {message.files.length > 0 ? (
        <div
          className={clsx(
            styles.files,
            message.files.some((file) => !file.isImage) && styles.filesWithDocuments
          )}
        >
          {message.files.map((file) => (
            <MessageFile
              key={file.id}
              file={file}
              onRetry={retryUploadId ? () => retryUpload(sessionId, retryUploadId) : null}
            />
          ))}
        </div>
      ) : null}
      {editing ? (
        <div className={styles.editor}>
          <textarea
            ref={textareaRef}
            className={styles.textarea}
            aria-label={t('editMessage')}
            autoFocus
            rows={1}
            value={draft}
            disabled={busy}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={(event) => {
              if (event.nativeEvent.isComposing) {
                return
              }
              if (event.key === 'Escape') {
                setEditing(false)
              } else if (event.key === 'Enter' && !event.shiftKey && !event.ctrlKey && !isMobile) {
                event.preventDefault()
                sendEdit()
              }
            }}
          />
          <div className={styles.editorActions}>
            <Button size="s" variant="outlined" onClick={() => setEditing(false)}>
              {t('cancel')}
            </Button>
            <Button size="s" disabled={!canSend} onClick={sendEdit}>
              {t('send')}
            </Button>
          </div>
        </div>
      ) : (
        <>
          {message.content ? (
            <div
              ref={bubbleRef}
              className={clsx(styles.bubble, isMobile && styles.bubbleLongPress)}
              onPointerDown={onBubblePointerDown}
              onPointerMove={onBubblePointerMove}
              onPointerUp={clearPress}
              onPointerCancel={clearPress}
              onPointerLeave={clearPress}
              onContextMenu={(event) => {
                if (isMobile) {
                  event.preventDefault()
                }
              }}
            >
              {message.content}
            </div>
          ) : null}
          {selecting ? null : (
            <div className={clsx(styles.bottom, isMobile && styles.bottomMobile)}>
              {!isMobile ? (
                <div className={clsx(styles.actions, isLast && styles.alwaysShow)}>
                  {message.content ? <CopyButton text={message.content} /> : null}
                  <IconButton
                    icon={<IconEditOutline16 />}
                    tooltip={t('editMessage')}
                    tooltipPlacement="bottom"
                    disabled={busy}
                    onClick={() => {
                      setDraft(message.content)
                      setEditing(true)
                    }}
                  />
                </div>
              ) : null}
              <BranchSwitcher versions={versions} disabled={busy} onSelect={onSelectVersion} />
            </div>
          )}
        </>
      )}
      {menu
        ? createPortal(
            <>
              <div className={styles.menuBackdrop} onClick={() => setMenu(null)} />
              <div
                className={styles.longPressMenu}
                style={{ left: menu.x, top: menu.y }}
                role="menu"
                aria-label={t('settings')}
              >
                <button
                  type="button"
                  role="menuitem"
                  className={styles.menuItem}
                  onClick={async () => {
                    setMenu(null)
                    if (message.content && (await copyText(message.content))) {
                      showToast({ key: 'copied' })
                    } else if (message.content) {
                      showToast({ key: 'copyFailed', type: 'error' })
                    }
                  }}
                >
                  <IconCopyOutline16 />
                  {t('copy')}
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className={styles.menuItem}
                  onClick={() => {
                    selectBubbleText()
                    setMenu(null)
                  }}
                >
                  <IconTextSelectOutline16 />
                  {t('selectText')}
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className={styles.menuItem}
                  disabled={busy}
                  onClick={() => {
                    setMenu(null)
                    setDraft(message.content)
                    setEditing(true)
                  }}
                >
                  <IconEditOutline16 />
                  {t('editMessageMenu')}
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className={styles.menuItem}
                  onClick={() => {
                    setMenu(null)
                    // 与 bot 回复下的分享按钮同一界面：进入分享选择并预选该消息所在轮
                    openShareSelect(sessionId, message.id)
                  }}
                >
                  <IconShareOutline16 />
                  {t('share')}
                </button>
              </div>
            </>,
            document.body
          )
        : null}
    </div>
  )
})
