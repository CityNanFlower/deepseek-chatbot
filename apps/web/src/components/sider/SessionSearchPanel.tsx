import { useRef, type ReactNode, type RefObject } from 'react'
import { createPortal } from 'react-dom'
import clsx from 'clsx'
import { effectiveLocale, useTranslate } from '../../i18n/index.js'
import { useSettings } from '../../services/settings.js'
import { openMessage } from '../../services/chat/store.js'
import type { SessionSearchHit } from '../../services/chat/search.js'
import { useDismiss } from '../base/anchored.js'
import { usePresence } from '../base/usePresence.js'
import { IconCloseOutline16, IconSearchOutline16, IconUserOutline16 } from '../base/icons.js'
import { IconButton } from '../base/IconButton.js'
import {
  setSessionSearchOpen,
  setSessionSearchQuery,
  useSessionSearch,
} from './sessionSearchState.js'
import { useSessionSearchHits } from './useSessionSearchHits.js'
import styles from './Sider.module.css'

const escapeRegExp = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

/** 命中片段里的关键词加粗，与官方搜索悬浮窗一致 */
export const highlight = (snippet: string, needle: string): ReactNode => {
  const parts = snippet.split(new RegExp(`(${escapeRegExp(needle)})`, 'ig'))
  return parts.map((part, index) => (index % 2 === 1 ? <strong key={index}>{part}</strong> : part))
}

export const hitTime = (createdAt: number, locale: string, yesterday: string) => {
  const date = new Date(createdAt)
  const now = new Date()
  const startOfDay = (time: Date) => new Date(time).setHours(0, 0, 0, 0)
  const diff = Math.round((startOfDay(now) - startOfDay(date)) / 86_400_000)
  if (diff <= 0) {
    return new Intl.DateTimeFormat(locale, { hour: '2-digit', minute: '2-digit' }).format(date)
  }
  if (diff === 1) {
    return yesterday
  }
  return new Intl.DateTimeFormat(locale, { month: 'long', day: 'numeric' }).format(date)
}

/**
 * 桌面端搜索悬浮窗：浮在会话列表右侧上方，输入行 + 带时间的命中列表；
 * 点窗外或 Esc 关闭。移动端不用它，搜索框与结果仍在抽屉内。
 */
export const SessionSearchPanel = ({
  anchorRef,
  collapsed = false,
}: {
  anchorRef: RefObject<HTMLElement | null>
  collapsed?: boolean
}) => {
  const t = useTranslate()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const open = useSessionSearch((state) => state.open)
  const query = useSessionSearch((state) => state.query)
  const { needle, hits, searching } = useSessionSearchHits()
  const floatingRef = useRef<HTMLDivElement>(null)
  const { mounted, exiting } = usePresence(open, 180)
  useDismiss(open, [anchorRef, floatingRef], () => setSessionSearchOpen(false))
  if (!mounted) {
    return null
  }
  const openHit = (hit: SessionSearchHit) => {
    openMessage(hit.sessionId, hit.messageId)
    setSessionSearchOpen(false)
  }
  return createPortal(
    <>
      <div
        className={clsx(styles.panelMask, exiting ? styles.panelMaskExit : styles.panelMaskEnter)}
      />
      <div
        ref={floatingRef}
        className={clsx(
          styles.panel,
          collapsed && styles.panelCollapsed,
          exiting ? styles.panelExit : styles.panelEnter
        )}
        role="dialog"
        aria-label={t('searchConversations')}
      >
        <div className={styles.panelHead}>
          <span className={styles.searchIcon}>
            <IconSearchOutline16 />
          </span>
          <input
            className={styles.panelInput}
            value={query}
            autoFocus
            placeholder={t('searchConversations')}
            aria-label={t('searchConversations')}
            onChange={(event) => setSessionSearchQuery(event.target.value)}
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
          <span className={styles.panelDivider} />
          <IconButton
            icon={<IconCloseOutline16 />}
            aria-label={t('close')}
            onClick={() => setSessionSearchOpen(false)}
          />
        </div>
        {needle === '' ? null : (
          <div className={styles.panelResults}>
            {searching ? (
              <div className={styles.searchStatus}>{t('searchConversationsSearching')}</div>
            ) : hits.length === 0 ? (
              <div className={styles.searchStatus}>{t('searchConversationsEmpty')}</div>
            ) : (
              hits.map((hit) => (
                <button
                  key={hit.messageId}
                  type="button"
                  className={styles.panelHit}
                  onClick={() => openHit(hit)}
                >
                  {hit.role === 'user' ? (
                    <span className={styles.panelHitAvatar}>
                      <IconUserOutline16 />
                    </span>
                  ) : null}
                  <span className={styles.panelHitBody}>
                    <span className={styles.panelHitTitle}>
                      {hit.sessionTitle || t('untitledChat')}
                    </span>
                    <span className={styles.panelHitSnippet}>{highlight(hit.snippet, needle)}</span>
                  </span>
                  <span className={styles.panelHitTime}>
                    {hitTime(hit.createdAt, locale, t('sessionHistoryTimelineLabelYesterday'))}
                  </span>
                </button>
              ))
            )}
          </div>
        )}
      </div>
    </>,
    document.body
  )
}
