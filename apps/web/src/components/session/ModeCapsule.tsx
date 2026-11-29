import clsx from 'clsx'
import type { ReactElement } from 'react'
import { effectiveLocale, useTranslate, type TranslationKey } from '../../i18n/index.js'
import { CAPSULE_MODE_ORDER, type ModeId } from '../../modes/modes.js'
import { setWelcomeMode, useWelcomeMode } from '../../modes/welcomeMode.js'
import { haptic } from '../../services/haptics.js'
import { useSettings } from '../../services/settings.js'
import { IconBoltFill16, IconDiamondFill16, IconPenFill16 } from '../base/icons.js'
import styles from './ModeCapsule.module.css'

/** 卡片图标：专家💎 / 极速⚡ / 创作✍，黄色填充（笔尾蓝），与官方 demo 一致 */
const MODE_ICONS: Record<ModeId, ReactElement> = {
  expert: <IconDiamondFill16 />,
  chat: <IconBoltFill16 />,
  create: <IconPenFill16 />,
}

/** 卡片全名带「模式」二字 */
const MODE_FULL_KEYS: Record<ModeId, TranslationKey> = {
  expert: 'modeExpertFull',
  chat: 'modeChatFull',
  create: 'modeCreateFull',
}

/** 英文用短名，避免三张卡在窄屏互相遮挡 */
const MODE_SHORT_KEYS: Record<ModeId, TranslationKey> = {
  expert: 'modeExpertName',
  chat: 'modeChatName',
  create: 'modeCreateName',
}

/**
 * 轮换位次：三张卡保持在同一水平线上（中心对齐），
 * 选中卡在最高层、稍大并有立体阴影；其余两张同尺寸落在左右两侧，
 * 切换时按循环顺序轮换过去（右 → 中 → 左 → 右）。
 */
const slotOf = (modeId: ModeId, selected: ModeId): 'selected' | 'left' | 'right' => {
  if (modeId === selected) {
    return 'selected'
  }
  const size = CAPSULE_MODE_ORDER.length
  const index = CAPSULE_MODE_ORDER.indexOf(modeId)
  const selectedIndex = CAPSULE_MODE_ORDER.indexOf(selected)
  return (index - selectedIndex + size) % size === 1 ? 'right' : 'left'
}

/**
 * 欢迎页模式选择（decisions §5 + 2026-11-17 反馈）：
 * - 三张卡片在同一水平线上轮换：选中卡稍大、最高层、浅蓝渐变 + 立体阴影；
 * - 仅设置「开启模式选择」时展示；关闭后欢迎页直接使用默认模式、不渲染本组件；
 * - 创作模式的模型档位（标准/强化）不在这里，放在输入区开关行。
 */
export const ModeCapsule = () => {
  const t = useTranslate()
  const showSelector = useSettings((state) => state.showModeSelector)
  const modeId = useWelcomeMode((state) => state.modeId)
  const english = effectiveLocale(useSettings((state) => state.locale)) !== 'zh-CN'
  const labelKeys = english ? MODE_SHORT_KEYS : MODE_FULL_KEYS

  if (!showSelector) {
    return null
  }

  return (
    <div className={styles.wrap}>
      <div role="radiogroup" aria-label={t('settingsDefaultMode')} className={styles.stage}>
        {CAPSULE_MODE_ORDER.map((id) => {
          const slot = slotOf(id, modeId)
          return (
            <button
              key={id}
              type="button"
              role="radio"
              aria-checked={modeId === id}
              className={clsx(
                styles.card,
                slot === 'selected' && styles.cardSelected,
                slot === 'left' && styles.cardLeft,
                slot === 'right' && styles.cardRight
              )}
              onClick={() => {
                if (modeId !== id) {
                  haptic('select')
                }
                setWelcomeMode(id)
              }}
            >
              <span className={styles.icon}>{MODE_ICONS[id]}</span>
              <span className={styles.label}>{t(labelKeys[id])}</span>
            </button>
          )
        })}
      </div>
    </div>
  )
}
