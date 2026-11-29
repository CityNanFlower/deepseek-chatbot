import { useIsMobile } from '../../app/viewport.js'
import { useTranslate, type TranslationKey } from '../../i18n/index.js'
import { modelSupportsVision, resolveSessionProfile } from '../../modes/modes.js'
import { useWelcomeMode } from '../../modes/welcomeMode.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import { ChatInput } from '../chatInput/ChatInput.js'
import { CreateToolbar } from '../chatInput/CreateToolbar.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import { ModeCapsule } from './ModeCapsule.js'
import { MobileHeader } from './MobileHeader.js'
import styles from './Welcome.module.css'

/**
 * 新对话：鲸鱼在上、问候语在下（与 Android 欢迎页一致）；
 * 开启模式选择时胶囊补在问候语与输入卡之间（官方视觉节奏），输入卡随模式/档位切换能力。
 */
export const Welcome = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const hasHistory = useChatStore((state) => state.sessions.length > 0)
  // 官方文案：窄屏固定「嗨！今天想聊些什么？」，宽屏有历史「欢迎回来，随时开始吧」，
  // 无历史「你好，有什么我能帮你的吗？」
  const greetingKey: TranslationKey = isMobile
    ? 'greetingHello4'
    : hasHistory
      ? 'greetingWelcomeBack1'
      : 'greetingHello2'
  // 开启模式选择 = 胶囊上的选择生效；关闭 = 直接使用设置里的默认模式（不渲染胶囊）
  const showModeSelector = useSettings((state) => state.showModeSelector)
  const defaultModeId = useSettings((state) => state.defaultModeId)
  const defaultCreateTier = useSettings((state) => state.createModelTier)
  const selectModeId = useWelcomeMode((state) => state.modeId)
  const selectCreateTier = useWelcomeMode((state) => state.createTier)
  const modeId = showModeSelector ? selectModeId : defaultModeId
  const createTier = showModeSelector ? selectCreateTier : defaultCreateTier
  return (
    <div className={styles.container}>
      {isMobile ? <MobileHeader /> : null}
      <div className={styles.welcome}>
        <div className={styles.hero}>
          <div className={styles.greetingRow}>
            {/* 自有鲸尾标识（MIT），不再使用官方 wordmark/鲸鱼图 */}
            <WhaleMark size={isMobile ? 52 : 56} />
            <div className={styles.greeting}>{t(greetingKey)}</div>
          </div>
          {/* 模式选择紧跟欢迎语（移动端不跟输入框一起吸底） */}
          {showModeSelector ? (
            <div className={styles.capsuleSlot}>
              <ModeCapsule />
            </div>
          ) : null}
        </div>
        <div className={styles.inputArea}>
          {/* 创作工具条占用正常布局：悬浮会盖住上方的模式胶囊 */}
          {modeId === 'create' ? (
            <div className={styles.createToolbarSlot}>
              <CreateToolbar sessionId={null} />
            </div>
          ) : null}
          <ChatInput
            sessionId={null}
            modeId={modeId}
            allowImages={modelSupportsVision(
              resolveSessionProfile(
                modeId,
                modeId === 'create' && createTier === 'pro' ? 'deepseek-v4-pro' : undefined
              ).model
            )}
          />
        </div>
      </div>
    </div>
  )
}
