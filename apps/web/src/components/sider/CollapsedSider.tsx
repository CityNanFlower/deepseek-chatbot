import { useRef } from 'react'
import clsx from 'clsx'
import { IconNewChatOutline20, IconPanelLeftOutline16, IconSearchOutline16 } from '../base/icons.js'
import { useTranslate } from '../../i18n/index.js'
import { setSiderCollapsed } from '../../services/settings.js'
import { newChat } from '../../services/chat/store.js'
import { IconButton } from '../base/IconButton.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import { SessionSearchPanel } from './SessionSearchPanel.js'
import { setSessionSearchOpen, useSessionSearch } from './sessionSearchState.js'
import styles from './Sider.module.css'

/** 收起后左上角：logo（点击展开）+ 胶囊工具栏（展开边栏 / 搜索对话 / 新对话） */
export const CollapsedSider = ({ exiting = false }: { exiting?: boolean }) => {
  const t = useTranslate()
  const searchOpen = useSessionSearch((state) => state.open)
  const searchAnchorRef = useRef<HTMLSpanElement>(null)
  return (
    <div className={clsx(styles.collapsed, exiting ? styles.collapsedExit : styles.collapsedEnter)}>
      <IconButton
        size="m"
        className={styles.logoButton}
        tooltip={t('expandSiderbarButton')}
        onClick={() => setSiderCollapsed(false)}
        icon={<WhaleMark size={32} still />}
      />
      <div className={styles.collapsedGroup}>
        <IconButton
          tone="primary"
          icon={<IconPanelLeftOutline16 />}
          tooltip={t('expandSiderbarButton')}
          onClick={() => setSiderCollapsed(false)}
        />
        <span ref={searchAnchorRef} className={styles.searchAnchor}>
          <IconButton
            tone="primary"
            icon={<IconSearchOutline16 />}
            tooltip={t('searchConversations')}
            onClick={() => setSessionSearchOpen(!searchOpen)}
          />
        </span>
        <IconButton
          tone="primary"
          icon={<IconNewChatOutline20 />}
          tooltip={t('newChat')}
          onClick={newChat}
        />
      </div>
      {exiting ? null : <SessionSearchPanel anchorRef={searchAnchorRef} collapsed />}
    </div>
  )
}
