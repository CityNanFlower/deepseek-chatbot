import { useEffect, useRef, useState } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import { modelSupportsVision, resolveSessionProfile } from '../../modes/modes.js'
import { useWelcomeMode } from '../../modes/welcomeMode.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import { ChatInput } from '../chatInput/ChatInput.js'
import { CreateToolbar } from '../chatInput/CreateToolbar.js'
import { useCaveatHidden } from '../chatInput/caveatState.js'
import { pickGreetingKey } from './greeting.js'
import { ModeCapsule } from './ModeCapsule.js'
import { MobileHeader } from './MobileHeader.js'
import styles from './Welcome.module.css'

/** 新对话：鲸鱼标记 + 问候语 + 模式选择（问候语下方）+ 输入框。桌面端居中；移动端输入框吸底 */
export const Welcome = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const hasHistory = useChatStore((state) => state.sessions.length > 0)
  const caveatHidden = useCaveatHidden((state) => state.hidden)
  const [greetingKey] = useState(() => pickGreetingKey(hasHistory))
  // 开启模式选择 = 胶囊上的选择生效；关闭 = 直接使用设置里的默认模式（不渲染胶囊）
  const showModeSelector = useSettings((state) => state.showModeSelector)
  const defaultModeId = useSettings((state) => state.defaultModeId)
  const defaultCreateTier = useSettings((state) => state.createModelTier)
  const selectModeId = useWelcomeMode((state) => state.modeId)
  const selectCreateTier = useWelcomeMode((state) => state.createTier)
  const modeId = showModeSelector ? selectModeId : defaultModeId
  const createTier = showModeSelector ? selectCreateTier : defaultCreateTier
  const welcomeRef = useRef<HTMLDivElement>(null)

  // 面板 / 键盘顶起与收回期间逐帧贴底，配合槽位高度过渡让位移平滑不跳变
  useEffect(() => {
    const element = welcomeRef.current
    if (!element) {
      return
    }
    const start = performance.now()
    let frame = 0
    const pin = (now: number) => {
      element.scrollTop = element.scrollHeight
      if (now - start < 320) {
        frame = requestAnimationFrame(pin)
      }
    }
    frame = requestAnimationFrame(pin)
    return () => cancelAnimationFrame(frame)
  }, [caveatHidden])
  return (
    <div className={styles.container}>
      {isMobile ? <MobileHeader /> : null}
      <div className={styles.welcome} ref={welcomeRef}>
        <div className={styles.hero}>
          <WhaleMark />
          <div className={styles.greeting}>{t(greetingKey)}</div>
          {/* 模式选择紧跟欢迎语（移动端不跟输入框一起吸底） */}
          {showModeSelector ? (
            <div className={styles.capsuleSlot}>
              <ModeCapsule />
            </div>
          ) : null}
        </div>
        {modeId === 'create' ? <CreateToolbar sessionId={null} /> : null}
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
        {isMobile ? (
          <div className={clsx(styles.caveat, caveatHidden && styles.caveatHidden)}>
            {t('contentCaveat')}
          </div>
        ) : null}
      </div>
    </div>
  )
}
