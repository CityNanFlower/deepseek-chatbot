import { useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import { openMessage, selectSession, useChatStore } from '../../services/chat/store.js'
import { listShares, removeShare, type ShareEntry } from '../../services/share/shareCard.js'
import { copyShareCard, reshare as reshareEntry } from '../../services/share/shareSession.js'
import { Button } from '../base/Button.js'
import { IconButton } from '../base/IconButton.js'
import {
  IconChevronRightOutline14,
  IconCopyOutline16,
  IconEllipsisVerticalOutline16,
  IconLinkOutline16,
  IconShareOutline16,
  IconTrashOutline16,
} from '../base/icons.js'
import { Menu } from '../base/Menu.js'
import { showToast } from '../base/toastState.js'
import { closeMobileSider } from '../sider/mobileSiderState.js'
import { closeSettings } from './settingsDialogState.js'
import styles from './Settings.module.css'

/** 数据管理入口：进入设置内的分享记录子页面，不另开浮窗 */
export const SharedSessions = ({ onOpen }: { onOpen: () => void }) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  if (isMobile) {
    return (
      <button type="button" className={styles.mRow} onClick={onOpen}>
        <span className={styles.mRowLabel}>{t('sharedSessions')}</span>
        <span className={styles.mChevron}>
          <IconChevronRightOutline14 />
        </span>
      </button>
    )
  }
  return (
    <div className={clsx(styles.cell, styles.row)}>
      <div className={styles.text}>
        <div className={styles.label}>{t('sharedSessions')}</div>
        <div className={styles.description}>{t('sharedSessionsDescription')}</div>
      </div>
      <Button variant="outlined" size="m" className={styles.cellButton} onClick={onOpen}>
        {t('view')}
      </Button>
    </div>
  )
}

const useShareActions = () => {
  const t = useTranslate()
  const [entries, setEntries] = useState<ShareEntry[]>(listShares)
  const [busyId, setBusyId] = useState<string | null>(null)

  const copy = async (entry: ShareEntry) => {
    setBusyId(entry.id)
    const ok = await copyShareCard(entry)
    setBusyId(null)
    showToast(ok ? { key: 'copied' } : { type: 'error', key: 'shareCopyFailed' })
  }

  const reshare = async (entry: ShareEntry) => {
    setBusyId(entry.id)
    const result = await reshareEntry(entry)
    setBusyId(null)
    if (result === 'saved' || result === 'shared') {
      showToast({ key: 'shareSaved' })
    } else if (result === 'failed') {
      showToast({ type: 'error', key: 'shareFailed' })
    }
  }

  return {
    entries,
    busyId,
    openChat: (entry: ShareEntry) => {
      // 直接定位到分享的那组对话（旧记录无锚点时落到会话开头）
      if (entry.lastMessageId) {
        openMessage(entry.sessionId, entry.lastMessageId)
      } else {
        selectSession(entry.sessionId)
      }
      closeSettings()
      // 移动端从边栏进入分享记录时，跳转后要一并收起边栏，否则停在边栏状态
      closeMobileSider()
    },
    reshare,
    copy,
    remove: (entry: ShareEntry) => {
      removeShare(entry.id)
      setEntries(listShares())
    },
    t,
  }
}

/** 设置内子页面：桌面为弹窗内换视图，移动端为整页卡片列表 */
export const SharedSessionsView = () => {
  const isMobile = useIsMobile()
  const sessions = useChatStore((state) => state.sessions)
  const { entries, busyId, openChat, reshare, copy, remove, t } = useShareActions()
  const exists = (entry: ShareEntry) => sessions.some((session) => session.id === entry.sessionId)
  const date = (entry: ShareEntry, long: boolean) =>
    long
      ? new Date(entry.at).toLocaleDateString(undefined, {
          year: 'numeric',
          month: 'long',
          day: 'numeric',
        })
      : new Date(entry.at).toLocaleDateString()

  if (entries.length === 0) {
    return <div className={styles.shareEmpty}>{t('sharedSessionsEmpty')}</div>
  }

  if (isMobile) {
    return (
      <div className={styles.shareCard}>
        {entries.map((entry) => (
          <div key={entry.id} className={styles.shareCardRow}>
            <button
              type="button"
              className={styles.shareCardTitle}
              disabled={!exists(entry)}
              onClick={() => openChat(entry)}
            >
              <span className={styles.shareCardName}>{entry.title}</span>
              <span className={styles.shareDate}>
                {t('sharedOn', { date: date(entry, false) })}
              </span>
            </button>
            <Menu
              options={[
                {
                  key: 'open',
                  label: t('openChat'),
                  icon: <IconLinkOutline16 />,
                  onSelect: () => openChat(entry),
                },
                {
                  key: 'share',
                  label: t('shareAgain'),
                  icon: <IconShareOutline16 />,
                  onSelect: () => void reshare(entry),
                },
                {
                  key: 'copy',
                  label: t('copy'),
                  icon: <IconCopyOutline16 />,
                  onSelect: () => void copy(entry),
                },
                {
                  key: 'delete',
                  label: t('delete'),
                  icon: <IconTrashOutline16 />,
                  danger: true,
                  onSelect: () => remove(entry),
                },
              ]}
            >
              {({ toggle }) => (
                <IconButton
                  size="m"
                  className={styles.shareCardMore}
                  icon={<IconEllipsisVerticalOutline16 />}
                  aria-label={t('more')}
                  disabled={busyId === entry.id}
                  onClick={toggle}
                />
              )}
            </Menu>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className={styles.shareList}>
      {entries.map((entry) => (
        <div key={entry.id} className={styles.shareRow}>
          <IconShareOutline16 />
          <button
            type="button"
            className={styles.shareTitleBtn}
            title={t('openChat')}
            disabled={!exists(entry)}
            onClick={() => openChat(entry)}
          >
            {entry.title}
          </button>
          <span className={styles.shareDate}>{t('sharedOn', { date: date(entry, true) })}</span>
          <IconButton
            icon={<IconCopyOutline16 />}
            tooltip={t('copy')}
            disabled={busyId === entry.id}
            onClick={() => void copy(entry)}
          />
          <IconButton
            icon={<IconTrashOutline16 />}
            tooltip={t('delete')}
            onClick={() => remove(entry)}
          />
        </div>
      ))}
    </div>
  )
}
