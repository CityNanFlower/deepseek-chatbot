import { useMemo, useState } from 'react'
import clsx from 'clsx'
import { useTranslate } from '../../i18n/index.js'
import { getReplyText } from '../../services/chat/reply.js'
import type { Session } from '../../services/chat/types.js'
import { shareRounds, type ShareMode } from '../../services/share/shareSession.js'
import type { ShareRound } from '../../services/share/shareCard.js'
import {
  IconCheckOutline16,
} from '../base/icons.js'
import { Button } from '../base/Button.js'
import { showToast } from '../base/toastState.js'
import {
  buildRounds,
  closeShareSelect,
  toggleAllShareRounds,
  useShareSelect,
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
export const SelectBox = ({ checked }: { checked: boolean }) => (
  <span className={clsx(styles.box, checked && styles.boxOn)}>
    {checked ? <IconCheckOutline16 /> : null}
  </span>
)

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
