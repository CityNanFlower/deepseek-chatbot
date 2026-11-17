import clsx from 'clsx'
import { memo, useRef, useState } from 'react'
import { useTranslate } from '../../i18n/index.js'
import {
  IconCheckOutline16,
  IconDownloadOutline16,
  IconEditOutline16,
  IconEllipsisOutline16,
  IconPinOutline16,
  IconSelectOutline16,
  IconTrashOutline16,
} from '../base/icons.js'
import { describeBackupError, exportSessions } from '../../services/chat/backup.js'
import { renameSession, selectSession, setSessionPinned } from '../../services/chat/store.js'
import { haptic } from '../../services/haptics.js'
import type { SessionSummary } from '../../services/chat/types.js'
import { downloadBlob } from '../../utils/download.js'
import { IconButton } from '../base/IconButton.js'
import { Menu, type MenuOption } from '../base/Menu.js'
import { Modal } from '../base/Modal.js'
import { showToast } from '../base/toastState.js'
import { closeMobileSider } from './mobileSiderState.js'
import {
  startSessionSelect,
  toggleSessionSelected,
  useSessionSelect,
} from './sessionSelectState.js'
import styles from './SessionItem.module.css'

const LONG_PRESS_MS = 500
const MOVE_TOLERANCE = 10

export const SessionItem = memo(function SessionItem({
  session,
  active,
  onDelete,
}: {
  session: SessionSummary
  active: boolean
  onDelete: () => void
}) {
  const t = useTranslate()
  const [editing, setEditing] = useState(false)
  const [sheet, setSheet] = useState(false)
  const selecting = useSessionSelect((state) => state.selecting)
  const selected = useSessionSelect((state) => state.selected.includes(session.id))
  const press = useRef<{ timer: number; x: number; y: number; fired: boolean } | null>(null)
  const displayTitle = session.title || t('untitledChat')

  const exportOne = async () => {
    try {
      const { name, blob } = await exportSessions([session.id])
      downloadBlob(name, blob)
    } catch (error) {
      showToast({ key: 'historyExportFailed', params: { message: describeBackupError(error) } })
    }
  }

  const options: MenuOption[] = [
    {
      key: 'rename',
      label: t('sessionItemMenuRenameOption'),
      icon: <IconEditOutline16 />,
      onSelect: () => setEditing(true),
    },
    {
      key: 'pin',
      label: session.pinned ? t('sessionItemMenuUnpinOption') : t('sessionItemMenuPinOption'),
      icon: <IconPinOutline16 />,
      onSelect: () => setSessionPinned(session.id, !session.pinned),
    },
    {
      key: 'export',
      label: t('sessionItemMenuExportOption'),
      icon: <IconDownloadOutline16 />,
      onSelect: () => void exportOne(),
    },
    {
      key: 'select',
      label: t('sessionItemMenuSelectOption'),
      icon: <IconSelectOutline16 />,
      onSelect: () => startSessionSelect(session.id),
    },
    {
      key: 'delete',
      label: t('delete'),
      icon: <IconTrashOutline16 />,
      danger: true,
      onSelect: onDelete,
    },
  ]

  const cancelPress = () => {
    if (press.current) {
      clearTimeout(press.current.timer)
    }
  }

  if (editing) {
    const finish = (title: string) => {
      setEditing(false)
      if (title.trim() && title.trim() !== displayTitle) {
        renameSession(session.id, title.trim())
      }
    }
    return (
      <input
        className={styles.renameInput}
        defaultValue={displayTitle}
        autoFocus
        onFocus={(event) => event.target.select()}
        onBlur={(event) => finish(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
            finish(event.currentTarget.value)
          } else if (event.key === 'Escape') {
            setEditing(false)
          }
        }}
      />
    )
  }

  return (
    <div
      className={clsx(styles.item, active && !selecting && styles.active)}
      onClick={() => {
        if (press.current?.fired) {
          press.current.fired = false
          return
        }
        if (selecting) {
          haptic('select')
          toggleSessionSelected(session.id)
          return
        }
        haptic('tap')
        selectSession(session.id)
        closeMobileSider()
      }}
      onContextMenu={(event) => event.preventDefault()}
      onTouchStart={(event) => {
        if (selecting || event.touches.length !== 1) {
          return
        }
        cancelPress()
        const touch = event.touches[0]
        press.current = {
          timer: window.setTimeout(() => {
            if (press.current) {
              press.current.fired = true
              haptic('longPress')
              setSheet(true)
            }
          }, LONG_PRESS_MS),
          x: touch.clientX,
          y: touch.clientY,
          fired: false,
        }
      }}
      onTouchMove={(event) => {
        if (!press.current || press.current.fired) {
          return
        }
        const touch = event.touches[0]
        if (
          Math.abs(touch.clientX - press.current.x) > MOVE_TOLERANCE ||
          Math.abs(touch.clientY - press.current.y) > MOVE_TOLERANCE
        ) {
          cancelPress()
          press.current = null
        }
      }}
      onTouchEnd={cancelPress}
      onTouchCancel={cancelPress}
    >
      <span
        className={clsx(styles.check, selecting && styles.checkVisible, selected && styles.checkOn)}
      >
        <IconCheckOutline16 />
      </span>
      <div className={styles.title}>{displayTitle}</div>
      {session.pinned && !selecting ? (
        <button
          type="button"
          className={styles.pinFlag}
          aria-label={t('sessionItemMenuUnpinOption')}
          onClick={(event) => {
            event.stopPropagation()
            setSessionPinned(session.id, false)
          }}
        >
          <IconPinOutline16 />
        </button>
      ) : null}
      {selecting ? null : (
        <div className={styles.action} onClick={(event) => event.stopPropagation()}>
          <Menu options={options}>
            {({ toggle }) => (
              <IconButton
                icon={<IconEllipsisOutline16 />}
                aria-label={t('more')}
                onClick={toggle}
              />
            )}
          </Menu>
        </div>
      )}
      <Modal open={sheet} title={displayTitle} onClose={() => setSheet(false)}>
        <div className={styles.sheet}>
          {options.map((option) => (
            <button
              key={option.key}
              type="button"
              className={clsx(styles.sheetOption, option.danger && styles.sheetDanger)}
              onClick={() => {
                setSheet(false)
                option.onSelect()
              }}
            >
              <span className={styles.sheetIcon}>{option.icon}</span>
              {option.label}
            </button>
          ))}
        </div>
      </Modal>
    </div>
  )
})
