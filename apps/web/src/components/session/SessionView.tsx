import { useEffect, useState } from 'react'
import { pushEscLayer } from '../../app/shortcuts.js'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import { modelSupportsVision, resolveSessionProfile } from '../../modes/modes.js'
import type { Session } from '../../services/chat/types.js'
import { renameSession } from '../../services/chat/store.js'
import { IconButton } from '../base/IconButton.js'
import { IconShareOutline16 } from '../base/icons.js'
import { ChatInput } from '../chatInput/ChatInput.js'
import { CreateToolbar } from '../chatInput/CreateToolbar.js'
import { useCaveatHidden } from '../chatInput/caveatState.js'
import { ContextStatusBar } from '../context/ContextStatusBar.js'
import { MessageList } from '../messages/MessageList.js'
import { ShareSelectBar } from '../share/ShareSelect.js'
import { closeShareSelect, openShareSelect, useShareSelect } from '../share/shareSelectState.js'
import { MobileHeader } from './MobileHeader.js'
import styles from './SessionView.module.css'

/** 桌面顶栏：标题整块 tab 点击即重命名，右上角分享键 */
const SessionHeader = ({
  session,
  title,
  siderCollapsed,
  selecting,
}: {
  session: Session
  title: string
  siderCollapsed: boolean
  selecting: boolean
}) => {
  const t = useTranslate()
  const [editing, setEditing] = useState(false)

  const finish = (value: string) => {
    setEditing(false)
    const next = value.trim()
    if (next && next !== title) {
      renameSession(session.id, next)
    }
  }

  return (
    <div className={styles.header}>
      <div className={clsx(styles.titleWrap, siderCollapsed && styles.withCollapsedSider)}>
        {editing ? (
          <input
            className={styles.titleInput}
            defaultValue={title}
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
            aria-label={t('sessionItemMenuRenameOption')}
          />
        ) : (
          <button
            type="button"
            className={styles.titleTab}
            title={t('sessionItemMenuRenameOption')}
            onClick={() => setEditing(true)}
          >
            <span className={styles.titleText}>{title}</span>
          </button>
        )}
      </div>
      {selecting ? null : (
        <IconButton
          size="m"
          className={styles.shareButton}
          icon={<IconShareOutline16 />}
          tooltip={t('share')}
          onClick={() => openShareSelect(session.id)}
        />
      )}
    </div>
  )
}

/** 会话页：标题栏（移动端为顶栏）+ 消息列表，输入框吸底 */
export const SessionView = ({
  session,
  streaming,
  siderCollapsed,
}: {
  session: Session
  streaming: boolean
  siderCollapsed: boolean
}) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const selecting = useShareSelect((state) => state.sessionId === session.id)
  const caveatHidden = useCaveatHidden((state) => state.hidden)
  const title = session.title || t('untitledChat')
  // 会话级模式只读（decisions §5）：开关与图片能力按建会话时绑定的模式
  const modeId = session.modeId ?? 'chat'
  const allowImages = modelSupportsVision(resolveSessionProfile(modeId, session.createModel).model)

  // 桌面选择态不遮罩整页：Esc 退出选择（设置弹窗后打开时由设置层优先处理）
  useEffect(() => {
    if (!selecting || isMobile) {
      return
    }
    return pushEscLayer(() => {
      closeShareSelect()
      return true
    })
  }, [selecting, isMobile])

  return (
    <div className={styles.view}>
      {isMobile ? (
        <MobileHeader title={title} onShare={() => openShareSelect(session.id)} />
      ) : (
        <SessionHeader
          session={session}
          title={title}
          siderCollapsed={siderCollapsed}
          selecting={selecting}
        />
      )}
      {/* 桌面：内容区为白色圆角卡片，顶栏与卡片外留出页面底色（对齐官方） */}
      <div className={styles.contentCard}>
        <MessageList
          session={session}
          streaming={streaming}
          selecting={selecting}
          footer={
            selecting && !isMobile ? (
              <ShareSelectBar session={session} />
            ) : (
              <div
                className={clsx(
                  styles.inputContainer,
                  modeId === 'create' && styles.inputContainerOpaque
                )}
              >
                {modeId === 'create' ? <CreateToolbar sessionId={session.id} /> : null}
                <ChatInput sessionId={session.id} modeId={modeId} allowImages={allowImages} />
                <ContextStatusBar sessionId={session.id} />
                <div className={clsx(styles.caveat, caveatHidden && styles.caveatHidden)}>
                  {t('contentCaveat')}
                </div>
              </div>
            )
          }
        />
      </div>
    </div>
  )
}
