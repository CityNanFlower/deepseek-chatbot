import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import {
  buildMessageVersions,
  getVisibleMessages,
  type MessageVersions,
} from '../../services/chat/branches.js'
import { selectMessageVersion, useChatStore } from '../../services/chat/store.js'
import type { Session } from '../../services/chat/types.js'
import { closeSearchPanel } from '../search/searchPanelState.js'
import { SelectBox } from '../share/ShareSelect.js'
import { buildRounds, toggleShareRound, useShareSelect } from '../share/shareSelectState.js'
import { AssistantMessage } from './AssistantMessage.js'
import { ScrollToBottomContext } from './scrollContext.js'
import { UserMessage } from './UserMessage.js'
import type { Message } from '../../services/chat/types.js'

/**
 * 会话共用可重试的附件上传失败入口，覆盖当前提问与历史消息中的附件。
 * 点击后按失败的回答重新补传附件并请求。
 */
const getUploadRetryId = (messages: Message[], streaming: boolean) => {
  const last = messages.at(-1)
  return !streaming &&
    last?.role === 'assistant' &&
    last.status === 'error' &&
    last.error?.kind === 'upload' &&
    last.error.retryable
    ? last.id
    : null
}
import styles from './MessageList.module.css'

/** 距底部小于该值时视为在底部，流式内容增长时跟随 */
const STICKY_THRESHOLD = 40
const EMPTY_VERSIONS: MessageVersions = { ids: [], index: -1 }

export const MessageList = ({
  session,
  streaming,
  footer,
  selecting = false,
}: {
  session: Session
  streaming: boolean
  footer: React.ReactNode
  /** 桌面分享选择态：消息左侧加勾选框，选中组灰底 */
  selecting?: boolean
}) => {
  const isMobile = useIsMobile()
  const t = useTranslate()
  const selectMode = selecting && !isMobile
  const selected = useShareSelect((state) => state.selected)
  const scrollRef = useRef<HTMLDivElement>(null)
  const contentRef = useRef<HTMLDivElement>(null)
  const footerRef = useRef<HTMLDivElement>(null)
  const stickyRef = useRef(true)
  const scrollTopRef = useRef(0)
  const restoreScrollRef = useRef<{ messageId: string; top: number } | null>(null)
  const [awayFromBottom, setAwayFromBottom] = useState(false)
  const [footerHeight, setFooterHeight] = useState(0)
  const messages = getVisibleMessages(session)
  const [previousVersions, setPreviousVersions] = useState(() =>
    buildMessageVersions(session, new Map())
  )
  const versions = useMemo(
    () => buildMessageVersions(session, previousVersions),
    [session, previousVersions]
  )
  if (versions !== previousVersions) {
    setPreviousVersions(versions)
  }
  const lastMessageId = messages.at(-1)?.id
  const scrollToBottom = useCallback(() => {
    const el = scrollRef.current
    if (el && stickyRef.current) {
      el.scrollTop = el.scrollHeight
      scrollTopRef.current = el.scrollTop
      setAwayFromBottom(false)
    }
  }, [])

  /** 用户点「回到底部」：强制贴底并恢复跟随 */
  const jumpToBottom = useCallback(() => {
    const el = scrollRef.current
    if (el) {
      stickyRef.current = true
      el.scrollTop = el.scrollHeight
      scrollTopRef.current = el.scrollTop
      setAwayFromBottom(false)
    }
  }, [])

  // 输入区（含附件面板/上下文卡）高度变化时，回底按钮跟着上移
  useLayoutEffect(() => {
    const footer = footerRef.current
    if (!footer) {
      return
    }
    const update = () => setFooterHeight(footer.getBoundingClientRect().height)
    update()
    const observer = new ResizeObserver(update)
    observer.observe(footer)
    return () => observer.disconnect()
  }, [])

  // 内容、键盘和输入框高度变化时，继续遵循当前跟随状态。
  useLayoutEffect(() => {
    const content = contentRef.current
    const scroll = scrollRef.current
    if (!content || !scroll) {
      return
    }
    const observer = new ResizeObserver(scrollToBottom)
    observer.observe(content)
    observer.observe(scroll)
    return () => observer.disconnect()
  }, [isMobile, scrollToBottom])

  // 切换版本后将选择器留在原位置，避免回答长短变化导致操作区跳出视口。
  useLayoutEffect(() => {
    const anchor = restoreScrollRef.current
    const scroll = scrollRef.current
    if (anchor && scroll) {
      const switcher = scroll.querySelector<HTMLElement>(
        `[data-message-version="${CSS.escape(anchor.messageId)}"]`
      )
      if (switcher) {
        scroll.scrollTop += switcher.getBoundingClientRect().top - anchor.top
      }
      restoreScrollRef.current = null
      return
    }
    stickyRef.current = true
    scrollToBottom()
  }, [session.id, lastMessageId, scrollToBottom])

  useEffect(closeSearchPanel, [session.id, lastMessageId])

  // 搜索跳转：滚动到命中消息并短暂高亮；声明在跟随底部的 effect 之后以覆盖其滚动。
  const focusMessageId = useChatStore((state) => state.focusMessageId)
  useLayoutEffect(() => {
    if (!focusMessageId) {
      return
    }
    useChatStore.setState({ focusMessageId: null })
    const scroll = scrollRef.current
    const target = scroll?.querySelector<HTMLElement>(
      `[data-message-id="${CSS.escape(focusMessageId)}"]`
    )
    if (!scroll || !target) {
      return
    }
    stickyRef.current = false
    target.scrollIntoView({ block: 'center' })
    scrollTopRef.current = scroll.scrollTop
    target.animate(
      [
        { backgroundColor: 'rgba(77, 107, 254, 0.14)' },
        { backgroundColor: 'rgba(77, 107, 254, 0)' },
      ],
      { duration: 1200, easing: 'ease-out' }
    )
  }, [focusMessageId, session.id])

  const selectVersion = useCallback(
    (messageId: string, anchorTop: number) => {
      if (streaming) {
        return
      }
      restoreScrollRef.current = { messageId, top: anchorTop }
      stickyRef.current = false
      closeSearchPanel()
      selectMessageVersion(session.id, messageId)
    },
    [session.id, streaming]
  )

  // 跨移动端断点时切换滚动层，并保持输入框及当前阅读位置。
  useLayoutEffect(() => {
    const el = scrollRef.current
    if (!el) {
      return
    }
    if (stickyRef.current) {
      scrollToBottom()
    } else {
      el.scrollTop = scrollTopRef.current
    }
    const onScroll = () => {
      const distance = el.scrollHeight - el.scrollTop - el.clientHeight
      const nearBottom = distance < STICKY_THRESHOLD
      // 仅在用户向上滚动时停止跟随底部，布局或内容增高时保持跟随状态。
      if (nearBottom) {
        stickyRef.current = true
      } else if (el.scrollTop < scrollTopRef.current) {
        stickyRef.current = false
      }
      // 离开底部超过一屏小段距离才浮出回底按钮，避免轻微滚动闪烁
      setAwayFromBottom((prev) => {
        const next = distance > 160
        return prev === next ? prev : next
      })
      scrollTopRef.current = el.scrollTop
    }
    el.addEventListener('scroll', onScroll, { passive: true })
    return () => el.removeEventListener('scroll', onScroll)
  }, [isMobile, scrollToBottom])

  const lastIndex = messages.length - 1
  const uploadRetryId = getUploadRetryId(messages, streaming)
  const renderMessage = (message: Message, index: number) =>
    message.role === 'user' ? (
      <UserMessage
        key={message.id}
        sessionId={session.id}
        message={message}
        retryUploadId={uploadRetryId}
        isFirst={index === 0}
        isLast={index === lastIndex || index === lastIndex - 1}
        busy={streaming}
        selecting={selectMode}
        versions={versions.get(message.id) ?? EMPTY_VERSIONS}
        onSelectVersion={selectVersion}
      />
    ) : (
      <AssistantMessage
        key={message.id}
        sessionId={session.id}
        message={message}
        isLast={index === lastIndex}
        streaming={streaming && index === lastIndex}
        busy={streaming}
        selecting={selectMode}
        versions={versions.get(message.id) ?? EMPTY_VERSIONS}
        onSelectVersion={selectVersion}
      />
    )
  // 选择态按轮分组：整组套灰底卡片，每条消息左侧一个勾选框
  const groups: { index: number; items: { message: Message; index: number }[] }[] = []
  if (selectMode) {
    const roundIndexOf = new Map<string, number>()
    buildRounds(session).forEach((round, index) => {
      if (round.user) {
        roundIndexOf.set(round.user.id, index)
      }
      if (round.assistant) {
        roundIndexOf.set(round.assistant.id, index)
      }
    })
    messages.forEach((message, index) => {
      const roundIndex = roundIndexOf.get(message.id) ?? groups.length
      const last = groups.at(-1)
      if (last && last.index === roundIndex) {
        last.items.push({ message, index })
      } else {
        groups.push({ index: roundIndex, items: [{ message, index }] })
      }
    })
  }
  return (
    <ScrollToBottomContext.Provider value={scrollToBottom}>
      <div className={styles.wrap}>
        <div ref={isMobile ? undefined : scrollRef} className={styles.container}>
          <div ref={isMobile ? scrollRef : undefined} className={styles.scroll}>
            <div ref={contentRef} className={styles.column}>
              {selectMode
                ? groups.map((group) => (
                    <div
                      key={group.index}
                      className={clsx(
                        styles.roundGroup,
                        selected[group.index] && styles.roundGroupOn
                      )}
                    >
                      {group.items.map(({ message, index }) => (
                        <div
                          key={message.id}
                          className={clsx(
                            styles.selectRow,
                            message.role === 'assistant' && styles.selectRowAssistant
                          )}
                        >
                          <button
                            type="button"
                            className={styles.selectCheck}
                            aria-pressed={!!selected[group.index]}
                            onClick={() => toggleShareRound(group.index, message.role)}
                          >
                            <SelectBox checked={!!selected[group.index]} />
                          </button>
                          <div className={styles.selectContent}>
                            {renderMessage(message, index)}
                          </div>
                        </div>
                      ))}
                    </div>
                  ))
                : messages.map((message, index) => renderMessage(message, index))}
            </div>
          </div>
          <div ref={footerRef} className={styles.footerSlot}>
            {footer}
          </div>
        </div>
        {/* 回到底部：离开底部后浮出；流式中外圈为品牌色进度弧 */}
        {awayFromBottom ? (
          <button
            type="button"
            className={clsx(styles.backToBottom, streaming && styles.backToBottomStreaming)}
            style={{ bottom: footerHeight + 12 }}
            aria-label={t('scrollToBottom')}
            onClick={jumpToBottom}
          >
            <svg width={20} height={20} viewBox="0 0 20 20" fill="none" aria-hidden>
              <path
                d="M10 3.5v11.2M5.4 10.2l4.6 4.6 4.6-4.6"
                stroke="currentColor"
                strokeWidth={1.5}
                strokeLinecap="round"
                strokeLinejoin="round"
              />
            </svg>
          </button>
        ) : null}
      </div>
    </ScrollToBottomContext.Provider>
  )
}
