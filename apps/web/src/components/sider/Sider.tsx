import clsx from 'clsx'
import { useEffect, useMemo, useRef, useState } from 'react'
import { effectiveLocale, useTranslate } from '../../i18n/index.js'
import {
  IconCloseOutline16,
  IconDownloadOutline16,
  IconEllipsisOutline16,
  IconHelpCircleOutline16,
  IconPanelLeftOutline16,
  IconChevronLeftOutline20,
  IconSmartphoneOutline16,
  IconPinOutline16,
  IconSearchOutline16,
  IconSelectOutline16,
  IconSettingsOutline16,
  IconUserOutline16,
  NewChatIcon,
} from '../base/icons.js'
import { setSiderCollapsed, useSettings } from '../../services/settings.js'
import { groupSessions } from '../../services/chat/sessionGroups.js'
import type { SessionSearchHit } from '../../services/chat/search.js'
import { describeBackupError, exportSessions } from '../../services/chat/backup.js'
import {
  newChat,
  openMessage,
  removeSession,
  setSessionPinned,
  useChatStore,
} from '../../services/chat/store.js'
import type { SessionSummary } from '../../services/chat/types.js'
import { downloadBlob } from '../../utils/download.js'
import { Button } from '../base/Button.js'
import { IconButton } from '../base/IconButton.js'
import { Menu } from '../base/Menu.js'
import { Modal } from '../base/Modal.js'
import { showToast } from '../base/toastState.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import { openHelpPage } from '../help/helpPageState.js'
import { openSettings } from '../settings/settingsDialogState.js'
import { closeMobileSider, useMobileSider } from './mobileSiderState.js'
import { SessionItem } from './SessionItem.js'
import { SessionSearchPanel, highlight, hitTime } from './SessionSearchPanel.js'
import { exitSessionSelect, startSessionSelect, useSessionSelect } from './sessionSelectState.js'
import {
  setSessionSearchOpen,
  setSessionSearchQuery,
  useSessionSearch,
} from './sessionSearchState.js'
import { useSessionSearchHits } from './useSessionSearchHits.js'
import styles from './Sider.module.css'

/** 下载手机应用：Release 建立前会 404，建立后即指向最新 APK */
const APP_DOWNLOAD_URL = 'https://github.com/citynanflower/deepseek-chatbot/releases/latest'

/**
 * 展开的侧边栏：品牌区（logo + 短名 + 搜索/收起）、常驻新对话、按时间分组的会话列表、底部设置。
 * 桌面端搜索为悬浮窗；移动端点搜索框或输入字符即抽屉原地扩为全屏（同一输入框不重挂载），
 * 跳转后重开边栏仍全屏显示上次结果；返回收为抽屉内联结果，关键词保留。
 * 历史右上角「多选」进入批量置顶/导出模式。
 */
export const Sider = ({
  mobile = false,
  collapsed = false,
}: {
  mobile?: boolean
  /** 桌面收起过渡中仍挂载但被宽度槽裁掉，此时不渲染搜索悬浮窗避免与收起态重复 */
  collapsed?: boolean
}) => {
  const t = useTranslate()
  const sessions = useChatStore((state) => state.sessions)
  const activeId = useChatStore((state) => state.activeId)
  const [now, setNow] = useState(Date.now)
  const groups = useMemo(() => groupSessions(sessions, now, t), [sessions, now, t])
  const [deleting, setDeleting] = useState<SessionSummary | null>(null)
  // 列表滚离顶部后才显示时间线渐隐，避免盖住首行选中态
  const [listScrolled, setListScrolled] = useState(false)
  const [deletePending, setDeletePending] = useState(false)
  const searchOpen = useSessionSearch((state) => state.open)
  const query = useSessionSearch((state) => state.query)
  const selecting = useSessionSelect((state) => state.selecting)
  const selected = useSessionSelect((state) => state.selected)
  const searchAnchorRef = useRef<HTMLSpanElement>(null)
  const searchPageOpen = mobile && searchOpen && !selecting
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const userName = useSettings((state) => state.userName)
  const avatar = useSettings((state) => state.avatar)
  const displayName = userName.trim() || t('siderUserFallbackName')
  const { needle, hits, searching } = useSessionSearchHits(mobile)
  const showHits = mobile && !selecting && searchPageOpen

  useEffect(() => {
    let timer: ReturnType<typeof setTimeout>
    const refresh = () => {
      clearTimeout(timer)
      const time = Date.now()
      setNow(time)
      const midnight = new Date(time).setHours(24, 0, 0, 0)
      timer = setTimeout(refresh, midnight - time)
    }
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        refresh()
      }
    }
    refresh()
    document.addEventListener('visibilitychange', onVisibilityChange)
    window.addEventListener('focus', refresh)
    return () => {
      clearTimeout(timer)
      document.removeEventListener('visibilitychange', onVisibilityChange)
      window.removeEventListener('focus', refresh)
    }
  }, [])

  const openHit = (hit: SessionSearchHit) => {
    openMessage(hit.sessionId, hit.messageId)
    closeMobileSider()
  }

  const allSelected = sessions.length > 0 && selected.length === sessions.length
  const pinSelected = () => {
    for (const id of selected) {
      setSessionPinned(id, true)
    }
    showToast({ key: 'sessionsPinned', params: { count: selected.length } })
    exitSessionSelect()
  }
  const exportSelected = async () => {
    try {
      const { name, blob } = await exportSessions(selected)
      downloadBlob(name, blob)
      exitSessionSelect()
    } catch (error) {
      showToast({ key: 'historyExportFailed', params: { message: describeBackupError(error) } })
    }
  }

  return (
    <div className={clsx(styles.sider, mobile && styles.mobile)}>
      {mobile && searchPageOpen ? (
        <div className={styles.searchHeader}>
          {/* 官方全屏搜索页：返回键 + 无边框输入行（高 60，底部细分割线） */}
          <IconButton
            size="xs"
            tone="primary"
            icon={<IconChevronLeftOutline20 />}
            aria-label={t('back')}
            onClick={() => setSessionSearchOpen(false)}
          />
          <div className={styles.searchBox}>
            <span className={styles.searchIcon}>
              <IconSearchOutline16 />
            </span>
            <input
              className={styles.searchInput}
              value={query}
              placeholder={t('searchConversations')}
              aria-label={t('searchConversations')}
              autoFocus
              onChange={(event) => setSessionSearchQuery(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Escape') {
                  setSessionSearchOpen(false)
                }
              }}
            />
            {query === '' ? null : (
              <button
                type="button"
                className={styles.searchClear}
                aria-label={t('close')}
                onClick={() => setSessionSearchQuery('')}
              >
                <IconCloseOutline16 />
              </button>
            )}
          </div>
        </div>
      ) : (
        <div className={styles.top}>
          <button
            type="button"
            className={styles.brand}
            title={t('newChat')}
            onClick={() => {
              newChat()
              closeMobileSider()
            }}
          >
            <span className={styles.brandMark}>
              <WhaleMark size={28} still />
            </span>
            <span className={styles.brandName}>
              <span className={styles.brandNameMain}>ChatBot</span>
              <span className={styles.brandNameSub}>for DeepSeek</span>
            </span>
          </button>
          <span ref={searchAnchorRef} className={styles.searchAnchor}>
            <IconButton
              tone="primary"
              className={clsx(searchOpen && styles.tabActive)}
              icon={<IconSearchOutline16 />}
              tooltip={t('searchConversations')}
              tooltipPlacement="bottom"
              onClick={() =>
                mobile ? setSessionSearchOpen(true) : setSessionSearchOpen(!searchOpen)
              }
            />
          </span>
          <IconButton
            tone="primary"
            icon={<IconPanelLeftOutline16 />}
            tooltip={t('collapseSiderbarButton')}
            tooltipPlacement="bottom"
            onClick={() => (mobile ? closeMobileSider() : setSiderCollapsed(true))}
          />
        </div>
      )}
      {showHits ? null : (
        <button
          type="button"
          className={styles.newChat}
          onClick={() => {
            newChat()
            closeMobileSider()
          }}
        >
          <span className={styles.newChatIcon}>
            <NewChatIcon />
          </span>
          {t('newChat')}
        </button>
      )}
      {selecting ? (
        <div className={styles.selectBar}>
          <span className={styles.selectCount}>
            {t('selectedCount', { count: selected.length })}
          </span>
          <IconButton
            icon={<IconSelectOutline16 />}
            tooltip={allSelected ? t('deselectAll') : t('selectAll')}
            onClick={() =>
              useSessionSelect.setState({ selected: allSelected ? [] : sessions.map((s) => s.id) })
            }
          />
          <IconButton
            icon={<IconPinOutline16 />}
            tooltip={t('sessionItemMenuPinOption')}
            disabled={selected.length === 0}
            onClick={pinSelected}
          />
          <IconButton
            icon={<IconDownloadOutline16 />}
            tooltip={t('exportSelected')}
            disabled={selected.length === 0}
            onClick={() => void exportSelected()}
          />
          <IconButton
            icon={<IconCloseOutline16 />}
            tooltip={t('exitSelect')}
            onClick={exitSessionSelect}
          />
        </div>
      ) : null}
      <div className={clsx(styles.listWrap, listScrolled && styles.listScrolled)}>
        <div
          className={styles.list}
          onScroll={(event) => {
            const scrolled = event.currentTarget.scrollTop > 2
            setListScrolled((prev) => (scrolled === prev ? prev : scrolled))
          }}
        >
          {showHits ? (
            searching ? (
              <div className={styles.searchStatus}>{t('searchConversationsSearching')}</div>
            ) : needle === '' ? (
              <div className={styles.searchStatus}>{t('searchConversationsHint')}</div>
            ) : hits.length === 0 ? (
              <div className={styles.searchStatus}>{t('searchConversationsEmpty')}</div>
            ) : (
              hits.map((hit) => (
                <button
                  key={hit.messageId}
                  type="button"
                  className={styles.searchHit}
                  onClick={() => openHit(hit)}
                >
                  {hit.role === 'user' ? (
                    <span className={styles.searchHitAvatar}>
                      <IconUserOutline16 />
                    </span>
                  ) : null}
                  <span className={styles.searchHitBody}>
                    <span className={styles.searchHitTitle}>
                      {hit.sessionTitle || t('untitledChat')}
                    </span>
                    <span className={styles.searchHitSnippet}>
                      {highlight(hit.snippet, needle)}
                    </span>
                  </span>
                  <span className={styles.searchHitTime}>
                    {hitTime(hit.createdAt, locale, t('sessionHistoryTimelineLabelYesterday'))}
                  </span>
                </button>
              ))
            )
          ) : (
            groups.map((group, index) => (
              <div key={group.key} className={styles.section}>
                <div className={styles.sectionHeader}>
                  {group.label}
                  {index === 0 && !selecting ? (
                    <IconButton
                      icon={<IconSelectOutline16 />}
                      tooltip={t('multiSelect')}
                      onClick={() => startSessionSelect()}
                    />
                  ) : null}
                </div>
                {group.sessions.map((session) => (
                  <SessionItem
                    key={session.id}
                    session={session}
                    active={session.id === activeId}
                    onDelete={() => setDeleting(session)}
                  />
                ))}
              </div>
            ))
          )}
        </div>
      </div>
      {searchPageOpen ? null : (
        <div className={styles.bottom}>
          <Menu
            anchorClassName={styles.userMenuAnchor}
            options={[
              {
                key: 'download-app',
                label: t('userMenuDownloadApp'),
                icon: <IconSmartphoneOutline16 />,
                onSelect: () =>
                  window.open(APP_DOWNLOAD_URL, '_blank', 'noopener,noreferrer'),
              },
              {
                key: 'settings',
                label: t('settingsDialogTitle'),
                icon: <IconSettingsOutline16 />,
                onSelect: () => {
                  closeMobileSider()
                  openSettings('general')
                },
              },
              {
                key: 'help',
                label: t('settingsHelpFeedback'),
                icon: <IconHelpCircleOutline16 />,
                onSelect: () => {
                  closeMobileSider()
                  openHelpPage()
                },
              },
            ]}
          >
            {({ open, toggle }) => (
              <button
                type="button"
                className={styles.userTab}
                aria-label={t('settings')}
                aria-haspopup="menu"
                aria-expanded={open}
                onClick={toggle}
              >
                <span className={styles.userAvatar}>
                  {avatar ? (
                    <img className={styles.userAvatarImage} src={avatar} alt="" />
                  ) : (
                    displayName.charAt(0).toUpperCase()
                  )}
                </span>
                <span className={styles.userName}>{displayName}</span>
                <span className={styles.userMore}>
                  <IconEllipsisOutline16 />
                </span>
              </button>
            )}
          </Menu>
        </div>
      )}
      {mobile || collapsed ? null : <SessionSearchPanel anchorRef={searchAnchorRef} />}
      <Modal
        open={deleting !== null}
        title={t('deleteSessionModalContentTitle')}
        onClose={() => {
          if (!deletePending) {
            setDeleting(null)
          }
        }}
        footer={
          <>
            <Button variant="outlined" disabled={deletePending} onClick={() => setDeleting(null)}>
              {t('cancel')}
            </Button>
            <Button
              variant="danger"
              disabled={deletePending}
              onClick={async () => {
                if (!deleting) {
                  return
                }
                setDeletePending(true)
                try {
                  if (await removeSession(deleting.id)) {
                    setDeleting(null)
                  } else {
                    showToast({ key: 'sessionDeleteFailed', type: 'error' })
                  }
                } finally {
                  setDeletePending(false)
                }
              }}
            >
              {t('delete')}
            </Button>
          </>
        }
      >
        {t('deleteSessionWithFilesDescription')}
      </Modal>
    </div>
  )
}

/** 移动端覆盖式边栏（对齐官方）：261px 抽屉 + 40% 黑色遮罩，主页面不位移；搜索时抽屉铺满视口。 */
export const MobileSider = () => {
  const open = useMobileSider((state) => state.open)
  const searchOpen = useSessionSearch((state) => state.open)
  const selecting = useSessionSelect((state) => state.selecting)
  const full = open && searchOpen && !selecting
  return (
    <>
      <div
        className={clsx(styles.scrim, open && styles.scrimOpen)}
        aria-hidden="true"
        onClick={closeMobileSider}
      />
      <div className={clsx(styles.drawer, open && styles.drawerOpen, full && styles.drawerSearch)}>
        <Sider mobile />
      </div>
    </>
  )
}
