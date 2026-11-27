import { useTranslate } from '../../i18n/index.js'
import clsx from 'clsx'
import { memo, useState } from 'react'
import {
  IconDislikeOutline16,
  IconLikeOutline16,
  IconQuotaOutline16,
  IconRefreshOutline16,
  IconShareOutline16,
  IconWarningOutline16,
} from '../base/icons.js'
import { useIsMobile } from '../../app/viewport.js'
import { useSettings } from '../../services/settings.js'
import { formatCompactTokens, usageInputTokens } from '../../utils/tokens.js'
import { describeReply } from '../../services/chat/describe.js'
import { setFeedback, useFeedback } from '../../services/chat/feedback.js'
import { canContinueReply } from '../../services/chat/reply.js'
import { continueReply, regenerateReply, useChatStore } from '../../services/chat/store.js'
import { openShareSelect } from '../share/shareSelectState.js'
import { stopReadAloud } from '../../services/speech/readAloud.js'
import type { AssistantMessage as AssistantMessageType } from '../../services/chat/types.js'
import { openSettings } from '../settings/settingsDialogState.js'
import { FeedbackSheet } from './FeedbackSheet.js'
import { UsageSheet } from './UsageSheet.js'
import { IconButton } from '../base/IconButton.js'
import { Button } from '../base/Button.js'
import { Markdown } from '../markdown/Markdown.js'
import { SiteThumbnails } from '../search/SiteLogo.js'
import { toggleSearchPanel, useSearchPanel } from '../search/searchPanelState.js'
import { ReadAloudButton } from './ReadAloudButton.js'
import { CopyButton } from './CopyButton.js'
import { ReplyArea } from './ReplyArea.js'
import { useReplyView } from './useReplyView.js'
import {
  BranchSwitcher,
  type MessageVersions,
  type SelectMessageVersion,
} from './BranchSwitcher.js'
import styles from './AssistantMessage.module.css'

const TOP_UP_URL = 'https://platform.deepseek.com/top_up'

export const AssistantMessage = memo(function AssistantMessage({
  sessionId,
  message,
  isLast,
  streaming,
  busy,
  versions,
  onSelectVersion,
  selecting = false,
}: {
  sessionId: string
  message: AssistantMessageType
  isLast: boolean
  streaming: boolean
  busy: boolean
  versions: MessageVersions
  onSelectVersion: SelectMessageVersion
  /** 分享选择态隐藏搜索摘要与消息操作行 */
  selecting?: boolean
}) {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const contextManagerEnabled = useSettings((state) => state.contextManagerEnabled)
  const [tokenPeek, setTokenPeek] = useState(false)
  const [feedbackOpen, setFeedbackOpen] = useState(false)
  const [usageOpen, setUsageOpen] = useState(false)
  const session = useChatStore((state) =>
    Object.hasOwn(state.sessionCache, sessionId) ? state.sessionCache[sessionId] : undefined
  )
  const view = useReplyView(message, streaming)
  const panelEntry = useSearchPanel((state) => state.entry)
  const feedback = useFeedback((state) => state.ratings[message.id])?.value
  const notice = streaming ? null : describeReply(message)
  // 安全拒绝：已下发的思考与正文按协议丢弃，只显示模板答复。
  const refused = message.stopReason === 'refusal'
  const answer = refused ? null : view.answer
  const responseText = [answer?.text, notice?.presentation === 'response' ? notice.text : null]
    .filter(Boolean)
    .join('\n\n')
  const copyText = responseText || notice?.text
  const waiting = streaming && view.steps.length === 0 && !view.answer && !message.thinking
  const summaryEntry = `${message.id}-summary`
  const usage = message.usage
  const showTokens = contextManagerEnabled && tokenPeek && usage
  const tokenLabel = usage
    ? t('messageTokenUsage', {
        input: formatCompactTokens(usageInputTokens(usage)),
        output: formatCompactTokens(usage.output_tokens),
        total: formatCompactTokens(usageInputTokens(usage) + usage.output_tokens),
      })
    : ''
  return (
    <div
      className={styles.message}
      data-message-id={message.id}
      onMouseEnter={() => {
        if (contextManagerEnabled && !isMobile) {
          setTokenPeek(true)
        }
      }}
      onMouseLeave={() => {
        if (!isMobile) {
          setTokenPeek(false)
        }
      }}
      onClick={(event) => {
        if (!contextManagerEnabled || !isMobile) {
          return
        }
        const target = event.target
        if (target instanceof Element && target.closest('button, a')) {
          return
        }
        setTokenPeek((value) => !value)
      }}
    >
      {refused ? null : (
        <ReplyArea
          message={message}
          view={view}
          streaming={streaming}
          hasResponse={!!responseText}
        />
      )}
      {answer ? (
        <Markdown
          className="ds-assistant-message-main-content"
          content={answer.markdown}
          loading={streaming}
          cacheKey={message.id}
          disableLink={false}
          sources={view.sources}
        />
      ) : null}
      {waiting ? (
        <div className={styles.waiting}>
          {[0, 1, 2].map((index) => (
            <span key={index} className={styles.waitingDot} />
          ))}
        </div>
      ) : null}
      {notice?.presentation === 'response' ? (
        <Markdown
          className="ds-assistant-message-main-content"
          content={notice.text}
          loading={false}
          cacheKey={`${message.id}-template`}
          disableLink={false}
        />
      ) : notice ? (
        <div className={styles.notice}>
          <IconWarningOutline16 />
          <span>
            {notice.text}
            {notice.action === 'apiKey' ? (
              <>
                {' '}
                <button
                  type="button"
                  className={styles.noticeAction}
                  onClick={() => openSettings('data')}
                >
                  {t('changeApiKey')}
                </button>
              </>
            ) : null}
            {notice.action === 'topUp' ? (
              <>
                {' '}
                <a
                  className={styles.noticeAction}
                  href={TOP_UP_URL}
                  target="_blank"
                  rel="noreferrer"
                >
                  {t('topUp')}
                </a>
              </>
            ) : null}
          </span>
        </div>
      ) : null}
      {!streaming && !refused && !selecting && view.searchResults.length > 0 ? (
        <div
          className={clsx(styles.summary, panelEntry === summaryEntry && styles.summaryActive)}
          onClick={() => toggleSearchPanel(summaryEntry, view.searchResults)}
        >
          <SiteThumbnails sources={view.searchResults} />
          <span>
            {t(
              view.searchResults.length === 1 ? 'messageSearchSummary' : 'messageSearchSummaries',
              { count: view.searchResults.length }
            )}
          </span>
        </div>
      ) : null}
      {streaming || selecting ? null : (
        <div className={styles.bottom}>
          {isLast && canContinueReply(message) ? (
            <div className={styles.continueRow}>
              <Button
                variant="outlined"
                size="s"
                disabled={busy}
                onClick={() => {
                  stopReadAloud()
                  continueReply(sessionId, message.id)
                }}
              >
                {t('continueGenerating')}
              </Button>
            </div>
          ) : null}
          <div className={styles.actionRow}>
            <BranchSwitcher versions={versions} disabled={busy} onSelect={onSelectVersion} />
            <div className={clsx(styles.actions, isLast && styles.alwaysShow)}>
              {copyText ? <CopyButton text={copyText} /> : null}
              {/* 官方操作行顺序：复制 → 重新生成 → 喜欢 → 不喜欢 → 朗读 → 分享 */}
              <IconButton
                icon={<IconRefreshOutline16 />}
                tooltip={t('regenerate')}
                tooltipPlacement="bottom"
                disabled={busy || refused}
                onClick={() => {
                  stopReadAloud()
                  regenerateReply(sessionId, message.id)
                }}
              />
              <IconButton
                icon={<IconLikeOutline16 />}
                tooltip={t('messageLike')}
                tooltipPlacement="bottom"
                aria-pressed={feedback === 'like'}
                className={feedback === 'like' ? styles.feedbackOn : undefined}
                onClick={() => setFeedback(message.id, 'like')}
              />
              <IconButton
                icon={<IconDislikeOutline16 />}
                tooltip={t('messageDislike')}
                tooltipPlacement="bottom"
                aria-pressed={feedback === 'dislike'}
                className={feedback === 'dislike' ? styles.feedbackOn : undefined}
                onClick={() => {
                  if (feedback === 'dislike') {
                    // 再次点击取消
                    setFeedback(message.id, 'dislike')
                    return
                  }
                  setFeedback(message.id, 'dislike', { sessionId })
                  setFeedbackOpen(true)
                }}
              />
              {responseText && !refused ? (
                <ReadAloudButton messageId={message.id} text={responseText} />
              ) : null}
              <IconButton
                icon={<IconShareOutline16 />}
                tooltip={t('share')}
                tooltipPlacement="bottom"
                disabled={refused || !responseText}
                onClick={() => openShareSelect(sessionId, message.id)}
              />
              {message.usage ? (
                <IconButton
                  icon={<IconQuotaOutline16 />}
                  tooltip={t('usageButton')}
                  tooltipPlacement="bottom"
                  onClick={() => setUsageOpen(true)}
                />
              ) : null}
            </div>
          </div>
          {showTokens ? <div className={styles.tokenRow}>{tokenLabel}</div> : null}
        </div>
      )}
      <FeedbackSheet
        open={feedbackOpen}
        messageId={message.id}
        sessionId={sessionId}
        model={message.model ?? 'deepseek-flash'}
        createdAt={message.createdAt}
        text={responseText ?? ''}
        onClose={() => setFeedbackOpen(false)}
      />
      {session ? (
        <UsageSheet
          open={usageOpen}
          message={message}
          session={session}
          onClose={() => setUsageOpen(false)}
        />
      ) : null}
    </div>
  )
})
