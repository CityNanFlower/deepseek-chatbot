import { create } from 'zustand'
import type { TtsVoice } from './api/speech.js'

export type { TtsVoice }
import { normalizeLocation, type UserLocation } from './location.js'
import { isCreateModelTier, isModeId, type CreateModelTier, type ModeId } from '../modes/modes.js'
import {
  DEFAULT_CONTEXT_BUDGET_CUSTOM_K,
  DEFAULT_CONTEXT_BUDGET_SETTING,
  isContextBudgetSetting,
  type ContextBudgetSetting,
} from '../context/profiles.js'

export type Locale = 'zh-CN' | 'en-US'

/** 语言设置：system 表示跟随浏览器语言，生效值由 i18n 的 effectiveLocale 解析 */
export type LocaleSetting = Locale | 'system'

/** 主题偏好；默认跟随系统 */
export type ThemePreference = 'light' | 'dark' | 'system'

/** 本机设置，存 localStorage：API Key、语言、主题、位置、朗读音色、深度思考与智能搜索开关、侧边栏收起状态 */
type Settings = {
  apiKey: string | null
  locale: LocaleSetting
  themePreference: ThemePreference
  location: UserLocation | null
  ttsVoice: TtsVoice
  thinking: boolean
  search: boolean
  siderCollapsed: boolean
  userName: string
  /** 本地头像 dataURL；DeepSeek 未开放账号资料接口，头像仅保存在本机 */
  avatar: string | null
  /** 思考内容自动折叠（个性化）：完成后折叠思考过程，生成中始终展开 */
  thinkingAutoCollapse: boolean
  /** 消息字体缩放档位；跟随系统时视为 1 */
  fontSizeScale: number
  fontSizeFollowSystem: boolean
  /** 新对话的默认模式；开启模式选择时为欢迎页胶囊初始值，关闭时直接生效 */
  defaultModeId: ModeId
  /** 是否在欢迎页显示模式选择：关闭 = 直接使用默认模式（decisions #3 补充） */
  showModeSelector: boolean
  /** 创作模式的模型档位：标准 flash / 强化 pro */
  createModelTier: CreateModelTier
  /** 移动端震动反馈（操作/状态提示时轻微振动）；默认开启 */
  haptics: boolean
  /** 上下文预算：跟随模式（默认）/ 固定 32/64/128/256K / 自定义 */
  contextBudget: ContextBudgetSetting
  /** 自定义预算 K tokens（16–512） */
  contextBudgetCustomK: number
  /** 上下文与记忆总开关：关闭后不做预算裁剪/记忆注入，也不显示 token 信息 */
  contextManagerEnabled: boolean
  /** 未成年人模式：按出生年月验证后开启/关闭（仅本机保存） */
  minorMode: boolean
}

const KEYS = {
  apiKey: 'chat-demo:api-key',
  locale: 'chat-demo:locale',
  location: 'chat-demo:location',
  themePreference: 'chat-demo:theme-preference',
  ttsVoice: 'chat-demo:tts-voice',
  thinking: 'chat-demo:thinking',
  search: 'chat-demo:search',
  siderCollapsed: 'chat-demo:sider-collapsed',
  userName: 'chat-demo:user-name',
  avatar: 'chat-demo:avatar',
  thinkingAutoCollapse: 'chat-demo:thinking-auto-collapse',
  fontSizeScale: 'chat-demo:font-size-scale',
  fontSizeFollowSystem: 'chat-demo:font-size-follow-system',
  defaultModeId: 'chat-demo:default-mode',
  createModelTier: 'chat-demo:create-model-tier',
  showModeSelector: 'chat-demo:show-mode-selector',
  haptics: 'chat-demo:haptics',
  minorMode: 'chat-demo:minor-mode',
  contextBudget: 'chat-demo:context-budget',
  contextBudgetCustomK: 'chat-demo:context-budget-custom-k',
  contextManagerEnabled: 'chat-demo:context-manager-enabled',
} as const

const read = (key: string) => {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

const write = (key: string, value: string | null) => {
  try {
    if (value === null) {
      localStorage.removeItem(key)
    } else {
      localStorage.setItem(key, value)
    }
  } catch {
    // 存储不可用时只在内存中生效
  }
}

/** 位置选择模式跟随浏览器语言，与应用内选择的界面语言无关。 */
export const isChineseBrowser = (): boolean =>
  (typeof navigator === 'undefined' ? 'zh' : navigator.language).toLowerCase().startsWith('zh')

const initialLocale = (): LocaleSetting => {
  const saved = read(KEYS.locale)
  if (saved === 'zh-CN' || saved === 'en-US' || saved === 'system') {
    return saved
  }
  return 'system'
}

/**
 * 消息字体缩放档位（共 7 档）：与官方 Android 420dpi 密度表换算的
 * 相对标准档比例一致 [0.85, 0.9, 1, 1.05, 1.1, 1.32, 1.485]。
 * 标准档（第三档）= 1.0（即 demo 原值 16/28）；跟随系统 = 标准档（Web 无法读取系统字号）。
 */
export const FONT_SCALES = [0.85, 0.9, 1, 1.05, 1.1, 1.32, 1.485] as const
export const STANDARD_FONT_INDEX = 2
/** 标准档缩放值（1.0 = demo 原值） */
export const STANDARD_FONT_SCALE = FONT_SCALES[STANDARD_FONT_INDEX]

const initialFontSizeScale = (): number => {
  const saved = Number(read(KEYS.fontSizeScale))
  return (FONT_SCALES as readonly number[]).includes(saved)
    ? saved
    : FONT_SCALES[STANDARD_FONT_INDEX]
}

const initialLocation = (): UserLocation | null => {
  try {
    const location = normalizeLocation(JSON.parse(read(KEYS.location) ?? 'null'))
    if (!location) {
      return null
    }
    return isChineseBrowser()
      ? location.region === 'CN' && location.province
        ? location
        : null
      : { region: location.region }
  } catch {
    return null
  }
}

/** 未保存过时跟随系统 */
const initialThemePreference = (): ThemePreference => {
  const saved = read(KEYS.themePreference)
  return saved === 'light' || saved === 'dark' ? saved : 'system'
}

/** 未保存过时使用服务端默认音色 stella（海星） */
const initialTtsVoice = (): TtsVoice => (read(KEYS.ttsVoice) === 'tide' ? 'tide' : 'stella')

/** 未保存过时默认极速模式 */
const initialDefaultModeId = (): ModeId => {
  const saved = read(KEYS.defaultModeId)
  return isModeId(saved) ? saved : 'chat'
}

/** 未保存过时创作模式默认标准档（flash） */
const initialCreateModelTier = (): CreateModelTier => {
  const saved = read(KEYS.createModelTier)
  return isCreateModelTier(saved) ? saved : 'flash'
}

/** 未保存过时上下文预算默认跟随模式（极速 128K、专家/创作 256K） */
const initialContextBudget = (): ContextBudgetSetting => {
  const saved = read(KEYS.contextBudget)
  return isContextBudgetSetting(saved) ? saved : DEFAULT_CONTEXT_BUDGET_SETTING
}

const initialContextBudgetCustomK = (): number => {
  const saved = Number(read(KEYS.contextBudgetCustomK))
  return Number.isFinite(saved) && saved >= 16 && saved <= 512
    ? Math.round(saved)
    : DEFAULT_CONTEXT_BUDGET_CUSTOM_K
}

export const useSettings = create<Settings>(() => ({
  apiKey: read(KEYS.apiKey),
  locale: initialLocale(),
  location: initialLocation(),
  themePreference: initialThemePreference(),
  ttsVoice: initialTtsVoice(),
  thinking: read(KEYS.thinking) === 'true',
  search: read(KEYS.search) === 'true',
  siderCollapsed: read(KEYS.siderCollapsed) === 'true',
  userName: read(KEYS.userName) ?? '',
  avatar: read(KEYS.avatar),
  thinkingAutoCollapse: read(KEYS.thinkingAutoCollapse) === 'true',
  fontSizeScale: initialFontSizeScale(),
  fontSizeFollowSystem: read(KEYS.fontSizeFollowSystem) !== 'false',
  defaultModeId: initialDefaultModeId(),
  createModelTier: initialCreateModelTier(),
  // 默认开启模式选择（保持既有欢迎页体验）
  showModeSelector: read(KEYS.showModeSelector) !== 'false',
  // 震动反馈默认开启（仅移动端有实际效果）
  haptics: read(KEYS.haptics) !== 'false',
  // 上下文预算默认跟随模式（极速 128K、专家/创作 256K）
  contextBudget: initialContextBudget(),
  contextBudgetCustomK: initialContextBudgetCustomK(),
  // 上下文与记忆默认关闭：开启后才显示 token 消耗、做预算裁剪与记忆注入
  contextManagerEnabled: read(KEYS.contextManagerEnabled) === 'true',
  minorMode: read(KEYS.minorMode) === 'true',
}))

export const setLocale = (locale: LocaleSetting) => {
  write(KEYS.locale, locale)
  useSettings.setState({ locale })
}

export const setLocation = (value: UserLocation | null) => {
  const location = normalizeLocation(value)
  write(KEYS.location, location ? JSON.stringify(location) : null)
  useSettings.setState({ location })
}

export const setThemePreference = (themePreference: ThemePreference) => {
  write(KEYS.themePreference, themePreference)
  useSettings.setState({ themePreference })
}

export const setTtsVoice = (ttsVoice: TtsVoice) => {
  write(KEYS.ttsVoice, ttsVoice)
  useSettings.setState({ ttsVoice })
}


export const setApiKey = (apiKey: string | null) => {
  write(KEYS.apiKey, apiKey)
  useSettings.setState({ apiKey })
}

export const setThinking = (thinking: boolean) => {
  write(KEYS.thinking, String(thinking))
  useSettings.setState({ thinking })
}

export const setSearch = (search: boolean) => {
  write(KEYS.search, String(search))
  useSettings.setState({ search })
}

export const setSiderCollapsed = (siderCollapsed: boolean) => {
  write(KEYS.siderCollapsed, String(siderCollapsed))
  useSettings.setState({ siderCollapsed })
}

export const setUserName = (userName: string) => {
  write(KEYS.userName, userName)
  useSettings.setState({ userName })
}

/** 头像 dataURL 仅保存在本机；传 null 移除 */
export const setAvatar = (avatar: string | null) => {
  write(KEYS.avatar, avatar)
  useSettings.setState({ avatar })
}

export const setThinkingAutoCollapse = (value: boolean) => {
  write(KEYS.thinkingAutoCollapse, String(value))
  useSettings.setState({ thinkingAutoCollapse: value })
}

export const setFontSizeScale = (scale: number) => {
  write(KEYS.fontSizeScale, String(scale))
  useSettings.setState({ fontSizeScale: scale })
}

export const setFontSizeFollowSystem = (value: boolean) => {
  write(KEYS.fontSizeFollowSystem, String(value))
  useSettings.setState({ fontSizeFollowSystem: value })
}

export const setDefaultModeId = (modeId: ModeId) => {
  write(KEYS.defaultModeId, modeId)
  useSettings.setState({ defaultModeId: modeId })
}

export const setCreateModelTier = (tier: CreateModelTier) => {
  write(KEYS.createModelTier, tier)
  useSettings.setState({ createModelTier: tier })
}

export const setShowModeSelector = (value: boolean) => {
  write(KEYS.showModeSelector, String(value))
  useSettings.setState({ showModeSelector: value })
}

export const setMinorMode = (value: boolean) => {
  write(KEYS.minorMode, value ? 'true' : null)
  useSettings.setState({ minorMode: value })
}

export const setHaptics = (value: boolean) => {
  write(KEYS.haptics, String(value))
  useSettings.setState({ haptics: value })
}

export const setContextBudget = (value: ContextBudgetSetting) => {
  write(KEYS.contextBudget, value)
  useSettings.setState({ contextBudget: value })
}

export const setContextBudgetCustomK = (value: number) => {
  const k = Math.min(512, Math.max(16, Math.round(value)))
  write(KEYS.contextBudgetCustomK, String(k))
  useSettings.setState({ contextBudgetCustomK: k })
}

export const setContextManagerEnabled = (value: boolean) => {
  write(KEYS.contextManagerEnabled, String(value))
  useSettings.setState({ contextManagerEnabled: value })
}
