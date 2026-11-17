import { IconMenuOutline20, IconNewChatOutline20, IconPhoneOutline20 } from '../base/icons.js'
import { useTranslate } from '../../i18n/index.js'
import { newChat } from '../../services/chat/store.js'
import { setAutoReadAloud, useSettings } from '../../services/settings.js'
import { stopReadAloud } from '../../services/speech/readAloud.js'
import { IconButton } from '../base/IconButton.js'
import { openMobileSider } from '../sider/mobileSiderState.js'
import { openVoiceCall } from '../../voice/callStore.js'
import styles from './MobileHeader.module.css'

/** 自动朗读开关图标：关闭时斜线从左上划到右下 */
const AutoReadAloudIcon = ({ muted }: { muted: boolean }) => (
  <svg width={20} height={20} viewBox="0 0 20 20" fill="none" xmlns="http://www.w3.org/2000/svg">
    <path
      d="M11 2.8L6.6 6.6H3v6.8h3.6L11 17.2V2.8Z"
      stroke="currentColor"
      strokeWidth={1.5}
      strokeLinejoin="round"
    />
    <path
      className={styles.wave}
      d="M13.6 7a4.2 4.2 0 0 1 0 6M16.2 4.6a7.6 7.6 0 0 1 0 10.8"
      stroke="currentColor"
      strokeWidth={1.5}
      strokeLinecap="round"
      style={{ opacity: muted ? 0 : 1 }}
    />
    <path
      className={styles.slash}
      d="M2.8 2.8L17.2 17.2"
      pathLength={1}
      stroke="currentColor"
      strokeWidth={1.5}
      strokeLinecap="round"
      style={{ strokeDashoffset: muted ? 0 : 1 }}
    />
  </svg>
)

/** 移动端顶栏：左侧菜单打开边栏；右上角自动朗读开关、语音通话、新对话 */
export const MobileHeader = ({ title }: { title?: string }) => {
  const t = useTranslate()
  const autoReadAloud = useSettings((state) => state.autoReadAloud)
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
          icon={<AutoReadAloudIcon muted={!autoReadAloud} />}
          aria-label={t('autoReadAloud')}
          onClick={() => {
            setAutoReadAloud(!autoReadAloud)
            if (autoReadAloud) {
              stopReadAloud()
            }
          }}
        />
        <IconButton
          size="xl"
          tone="primary"
          icon={<IconPhoneOutline20 />}
          aria-label={t('voiceCall')}
          onClick={openVoiceCall}
        />
        <IconButton
          size="xl"
          tone="primary"
          icon={<IconNewChatOutline20 />}
          aria-label={t('newChat')}
          onClick={newChat}
        />
      </div>
    </div>
  )
}
