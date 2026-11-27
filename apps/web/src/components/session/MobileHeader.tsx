import { IconMenuOutline20, IconNewChatOutline20, IconShareOutline16 } from '../base/icons.js'
import { useTranslate } from '../../i18n/index.js'
import { newChat } from '../../services/chat/store.js'
import { IconButton } from '../base/IconButton.js'
import { openMobileSider } from '../sider/mobileSiderState.js'
import styles from './MobileHeader.module.css'

/**
 * 移动端顶栏（对齐官方）：左侧菜单；会话页中间标题、右侧「新对话 + 分享」；新对话页只有「新对话」。
 */
export const MobileHeader = ({ title, onShare }: { title?: string; onShare?: () => void }) => {
  const t = useTranslate()
  return (
    <div className={styles.header}>
      <IconButton
        size="xl"
        tone="primary"
        icon={<IconMenuOutline20 />}
        aria-label={t('expandSiderbarButton')}
        onClick={openMobileSider}
      />
      <div className={styles.title}>{title ?? ''}</div>
      <div className={styles.actions}>
        <IconButton
          size="xl"
          tone="primary"
          icon={<IconNewChatOutline20 />}
          aria-label={t('newChat')}
          onClick={newChat}
        />
        {title && onShare ? (
          <IconButton
            size="xl"
            tone="primary"
            icon={<IconShareOutline16 />}
            aria-label={t('share')}
            onClick={onShare}
          />
        ) : null}
      </div>
    </div>
  )
}
