import { create } from 'zustand'
import { useSettings } from '../services/settings.js'
import type { ChatModel } from '../services/api/types.js'
import type { GenreId } from '../services/chat/genres.js'
import { BUILTIN_PRESET_ID } from '../services/chat/presets.js'
import { MODE_PROFILES, type CreateModelTier, type ModeId } from './modes.js'

/**
 * 欢迎页（新对话）选中的模式：胶囊只改这里，会话在提交首条消息时绑定，
 * 之后只读（decisions §5：会话中禁切，会话内不放模式元素）。
 * 初始值来自设置的「默认模式」与「创作模型档」。
 */
type WelcomeModeState = {
  modeId: ModeId
  /** 创作模式的模型档位；非创作模式忽略 */
  createTier: CreateModelTier
  /** 创作模式的预设；'none' 表示不预设 */
  presetId: string
  /** 创作模式的体裁 */
  genreId: GenreId
  /** 创作模式的采样温度（0.85–1.0） */
  temperature: number
}

export const CREATE_TEMPERATURE_MIN = 0.85
export const CREATE_TEMPERATURE_MAX = 1
export const DEFAULT_CREATE_TEMPERATURE = 1

export const clampCreateTemperature = (value: number): number =>
  Math.min(CREATE_TEMPERATURE_MAX, Math.max(CREATE_TEMPERATURE_MIN, value))

export const useWelcomeMode = create<WelcomeModeState>(() => ({
  modeId: useSettings.getState().defaultModeId,
  createTier: useSettings.getState().createModelTier,
  presetId: BUILTIN_PRESET_ID,
  genreId: 'free',
  temperature: DEFAULT_CREATE_TEMPERATURE,
}))

export const setWelcomeMode = (modeId: ModeId) => {
  useWelcomeMode.setState({ modeId })
}

export const setWelcomeCreateTier = (createTier: CreateModelTier) => {
  useWelcomeMode.setState({ createTier })
}

export const setWelcomePresetId = (presetId: string) => {
  useWelcomeMode.setState({ presetId })
}

export const setWelcomeGenreId = (genreId: GenreId) => {
  useWelcomeMode.setState({ genreId })
}

export const setWelcomeTemperature = (temperature: number) => {
  useWelcomeMode.setState({ temperature: clampCreateTemperature(temperature) })
}

/** 开启新对话时回到设置里的默认模式：默认值变更立即对新对话生效 */
export const resetWelcomeMode = () => {
  const settings = useSettings.getState()
  useWelcomeMode.setState({
    modeId: settings.defaultModeId,
    createTier: settings.createModelTier,
    presetId: BUILTIN_PRESET_ID,
    genreId: 'free',
    temperature: DEFAULT_CREATE_TEMPERATURE,
  })
}

/**
 * 欢迎页当前生效的模式：开启模式选择时跟随胶囊，关闭时直接用设置的默认模式
 * （decisions #3 补充：二者互斥，关闭选择 = 不展示模式选择）。
 */
export const effectiveWelcomeMode = (): { modeId: ModeId; createTier: CreateModelTier } => {
  const settings = useSettings.getState()
  const state = useWelcomeMode.getState()
  return settings.showModeSelector
    ? { modeId: state.modeId, createTier: state.createTier }
    : { modeId: settings.defaultModeId, createTier: settings.createModelTier }
}

/** 新会话按欢迎页有效模式绑定模式与创作选项 */
export const welcomeSessionMode = (): {
  modeId: ModeId
  createModel?: ChatModel
  presetId?: string
  genreId?: GenreId
  temperature?: number
} => {
  const { modeId, createTier } = effectiveWelcomeMode()
  const { presetId, genreId, temperature } = useWelcomeMode.getState()
  if (modeId === 'create') {
    return {
      modeId,
      createModel: createTier === 'pro' ? 'deepseek-v4-pro' : MODE_PROFILES.create.model,
      presetId,
      genreId,
      temperature: clampCreateTemperature(temperature),
    }
  }
  return { modeId }
}
