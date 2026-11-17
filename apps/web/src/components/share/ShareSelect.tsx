import { useEffect, useMemo, useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import { getReplyText } from '../../services/chat/reply.js'
import { useChatStore } from '../../services/chat/store.js'
import type { Session } from '../../services/chat/types.js'
import { shareRounds, type ShareMode } from '../../services/share/shareSession.js'
import type { ShareRound } from '../../services/share/shareCard.js'
import {
  IconCheckOutline16,
  IconCloseOutline16,
  IconEllipsisOutline16,
  IconImageOutline20,
  IconWeChatFill20,
} from '../base/icons.js'
import { Button } from '../base/Button.js'
import { showToast } from '../base/toastState.js'
import { useSettingsDialog } from '../settings/settingsDialogState.js'
import {
  buildRounds,
  closeShareSelect,
  toggleAllShareRounds,
  toggleShareRound,
  useShareSelect,
  type ShareRoundRole,
} from './shareSelectState.js'
import styles from './ShareSelect.module.css'

/** 勾选逻辑与分享动作：移动端整页与桌面底栏共用 */
export const useShareSelection = (session: Session) => {
  const t = useTranslate()
  const selected = useShareSelect((state) => state.selected)
  const rounds = useMemo(() => buildRounds(session), [session])
  const [busy, setBusy] = useState(false)
  const title = session.title || t('untitledChat')
  const count = Object.keys(selected).length
  const allSelected = rounds.length > 0 && count === rounds.length

  const act = async (mode: ShareMode) => {
    if (count === 0 || busy) {
      return
    }
    const entries: ShareRound[] = []
    rounds.forEach((round, index) => {
      if (!selected[index]) {
        return
      }
      if (round.user?.content) {
        entries.push({ role: 'user', text: round.user.content })
      }
      if (round.assistant) {
        const text = getReplyText(round.assistant)
        if (text) {
          entries.push({ role: 'assistant', text })
        }
      }
    })
    if (entries.length === 0) {
      return
    }
    // 锚点 = 勾选的最后一轮的最后一条消息（查看会话时定位落到最后一组）
    let lastMessageId: string | undefined
    for (let i = rounds.length - 1; i >= 0; i -= 1) {
      if (!selected[i]) {
        continue
      }
      // 定位到该组对话的用户消息处
      lastMessageId = rounds[i].user?.id ?? rounds[i].assistant?.id ?? undefined
      if (lastMessageId) {
        break
      }
    }
    setBusy(true)
    const result = await shareRounds(session.id, title, entries, mode, lastMessageId)
    setBusy(false)
    if (result === 'saved') {
      showToast({ key: mode === 'wechat' ? 'shareWechatHint' : 'shareSaved' })
      closeShareSelect()
    } else if (result === 'shared') {
      showToast({ key: 'shareSaved' })
      closeShareSelect()
    } else if (result === 'markdown') {
      showToast({ key: 'shareMarkdownSaved' })
      closeShareSelect()
    } else if (result === 'failed') {
      showToast({ type: 'error', key: 'shareFailed' })
    }
  }

  return { rounds, selected, count, allSelected, busy, act }
}

/** 勾选圈：未选灰描边；选中的锚点实心品牌蓝，同组另一条浅蓝 */
const Circle = ({ state }: { state: 'off' | 'anchor' | 'partner' }) => (
  <span
    className={clsx(
      styles.circle,
      state === 'anchor' && styles.circleOn,
      state === 'partner' && styles.circlePart
    )}
  >
    {state !== 'off' ? <IconCheckOutline16 /> : null}
  </span>
)

/** 桌面方形勾选框：选中实心品牌蓝 + 白勾 */
export const SelectBox = ({ checked }: { checked: boolean }) => (
  <span className={clsx(styles.box, checked && styles.boxOn)}>
    {checked ? <IconCheckOutline16 /> : null}
  </span>
)

const ShareSelectBody = ({ session }: { session: Session }) => {
  const t = useTranslate()
  const { rounds, selected, count, allSelected, busy, act } = useShareSelection(session)

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      // 设置页开着时 Escape 只关设置，保留勾选状态
      if (event.key === 'Escape' && !useSettingsDialog.getState().open) {
        closeShareSelect()
      }
    }
    // 捕获阶段先于 Modal 的 document 监听：设置开着时 Escape 只关设置
    window.addEventListener('keydown', onKey, true)
    return () => window.removeEventListener('keydown', onKey, true)
  }, [])

  const circleState = (index: number, role: ShareRoundRole): 'off' | 'anchor' | 'partner' => {
    const anchor = selected[index]
    if (!anchor) {
      return 'off'
    }
    return anchor === role ? 'anchor' : 'partner'
  }

  return (
    <div className={styles.page}>
      <div className={styles.list}>
        <button
          type="button"
          className={styles.selectAll}
          onClick={() => toggleAllShareRounds(session)}
        >
          <Circle state={allSelected ? 'anchor' : 'off'} />
          <span>{t('shareSelectAll')}</span>
        </button>
        {rounds.map((round, index) => (
          <div key={round.user?.id ?? round.assistant?.id ?? index} className={styles.round}>
            {round.user ? (
              <div className={styles.userRow}>
                <button
                  type="button"
                  className={styles.checkCell}
                  aria-label={t('shareSelectAll')}
                  onClick={() => toggleShareRound(index, 'user')}
                >
                  <Circle state={circleState(index, 'user')} />
                </button>
                <div className={styles.userBubble}>{round.user.content}</div>
              </div>
            ) : null}
            {round.assistant ? (
              <div className={styles.assistantRow}>
                <button
                  type="button"
                  className={styles.checkCell}
                  aria-label={t('shareSelectAll')}
                  onClick={() => toggleShareRound(index, 'assistant')}
                >
                  <Circle state={circleState(index, 'assistant')} />
                </button>
                <div className={styles.assistantText}>{getReplyText(round.assistant)}</div>
              </div>
            ) : null}
          </div>
        ))}
      </div>
      <div className={styles.sheet}>
        <div className={styles.sheetHead}>
          <span className={styles.sheetTitle}>{t('shareSelectedCount', { count })}</span>
          <button
            type="button"
            className={styles.sheetClose}
            aria-label={t('close')}
            onClick={closeShareSelect}
          >
            <IconCloseOutline16 />
          </button>
        </div>
        <div className={styles.actions}>
          <button
            type="button"
            className={styles.action}
            disabled={count === 0 || busy}
            onClick={() => void act('save')}
          >
            <span className={clsx(styles.disc, styles.discImage)}>
              <IconImageOutline20 />
            </span>
            <span className={styles.actionLabel}>{t('shareGenerateImage')}</span>
          </button>
          <button
            type="button"
            className={styles.action}
            disabled={count === 0 || busy}
            onClick={() => void act('wechat')}
          >
            <span className={clsx(styles.disc, styles.discWechat)}>
              <IconWeChatFill20 />
            </span>
            <span className={styles.actionLabel}>{t('shareToWechat')}</span>
          </button>
          <button
            type="button"
            className={styles.action}
            disabled={count === 0 || busy}
            onClick={() => void act('more')}
          >
            <span className={clsx(styles.disc, styles.discMore)}>
              <IconEllipsisOutline16 />
            </span>
            <span className={styles.actionLabel}>{t('shareMore')}</span>
          </button>
        </div>
      </div>
    </div>
  )
}

/** 桌面底栏：左侧全选 + 已选组数，右侧取消与分享动作；不遮挡边栏 */
export const ShareSelectBar = ({ session }: { session: Session }) => {
  const t = useTranslate()
  const { count, allSelected, busy, act } = useShareSelection(session)
  return (
    <div className={styles.bar}>
      <div className={styles.barLeft}>
        <button
          type="button"
          className={styles.barSelectAll}
          onClick={() => toggleAllShareRounds(session)}
        >
          <SelectBox checked={allSelected} />
          <span>{t('shareSelectAll')}</span>
        </button>
        <span className={styles.barDivider} />
        <span className={styles.barCount}>{t('shareSelectedCountDesktop', { count })}</span>
      </div>
      <div className={styles.barActions}>
        <Button variant="outlined" size="m" onClick={closeShareSelect}>
          {t('cancel')}
        </Button>
        <Button
          variant="outlined"
          size="m"
          disabled={count === 0 || busy}
          onClick={() => void act('wechat')}
        >
          {t('shareToWechat')}
        </Button>
        <Button
          variant="outlined"
          size="m"
          disabled={count === 0 || busy}
          onClick={() => void act('more')}
        >
          {t('shareMore')}
        </Button>
        <Button size="m" disabled={count === 0 || busy} onClick={() => void act('save')}>
          {t('shareGenerateImage')}
        </Button>
      </div>
    </div>
  )
}

/** 移动端分享选择态：整页勾选对话轮次，底部面板生成图片 / 分享到微信 / 更多分享 */
export const ShareSelect = () => {
  const isMobile = useIsMobile()
  const sessionId = useShareSelect((state) => state.sessionId)
  const session = useChatStore((state) =>
    sessionId !== null && Object.hasOwn(state.sessionCache, sessionId)
      ? state.sessionCache[sessionId]
      : undefined
  )
  if (!isMobile || sessionId === null || !session) {
    return null
  }
  return <ShareSelectBody key={sessionId} session={session} />
}
