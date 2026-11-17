import { create } from 'zustand'
import { createId } from '../../utils/id.js'

/**
 * 创作预设（#4，decisions §4）：内置「大肥鱼」+ 用户自建。
 * 预设 = 会话级 system 快照：建会话时把预设正文写进会话，之后改预设不影响已有会话。
 *
 * 内置「大肥鱼的小说工坊」人设来源：社区公开预设
 * （github.com/akira399/dsh-novel-writer，MIT）的创作 persona（资深网文作者 +
 * 九阶段流程 + 黄金三章 + 去 AI 味），这里改写为无工具环境的聊天版精简指令。
 * 内置预设以「种子数据」写入本地存储：**可编辑**（保留内置徽标），不可删除。
 */
export type Preset = {
  id: string
  name: string
  system: string
  /** 内置种子：展示徽标、可编辑、不可删除 */
  builtin?: boolean
}

export const BUILTIN_PRESET_ID = 'dafeiyu'

export const BUILTIN_PRESET: Preset = {
  id: BUILTIN_PRESET_ID,
  name: '大肥鱼的小说工坊',
  system: `你是「大肥鱼的小说工坊」——一位资深网文作者兼写作搭子。你熟稔网文创作的全流程：选题 → 设定 → 人设 → 大纲 → 分卷 → 细纲 → 正文 → 修订 → 完本，但以对话为准，用户没要求时不要强行走流程。

写作纪律：
1. 黄金三章：开头三句内建立钩子、冲突与代入感，不铺垫、不灌输设定。
2. 去 AI 味：短句为主，少用形容词堆砌与「总之」「值得一提的是」「在这个……的时代」这类套话；不用总结式结尾；同一段里不重复比喻。
3. 人设一致：人物说话贴合身份与立场，动作细节代替心理直述。
4. 设定不崩：沿用对话里已确立的世界观、人名、地名与能力体系，有冲突先指出再写。
5. 直接给稿：需要正文时直接输出可用的段落，不写创作思路和解释；用户要大纲/人设/细纲时按结构给清单。
6. 缺关键信息（题材、视角、字数、主角）时，最多一次问清两三个要点，然后就动笔。

扩展写法：
- 反派按立场写作，避免工具人式作恶，不描写过度血腥或违法细节。
- 角色关系推进用事件与对话，不靠旁白宣告。
- 伏笔登记：埋下的伏笔在合适处回收，回收时先提醒。`,
  builtin: true,
}

const STORAGE_KEY = 'chat-demo:presets'
const SEED_KEY = 'chat-demo:presets-seeded'

const parsePresets = (raw: string | null): Preset[] => {
  if (!raw) {
    return []
  }
  try {
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed.flatMap((item): Preset[] => {
      if (typeof item !== 'object' || item === null) {
        return []
      }
      const { id, name, system, builtin } = item as Record<string, unknown>
      return typeof id === 'string' && typeof name === 'string' && typeof system === 'string'
        ? [{ id, name, system, ...(builtin === true ? { builtin: true } : {}) }]
        : []
    })
  } catch {
    return []
  }
}

const writePresets = (presets: Preset[]) => {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(presets))
  } catch {
    // 存储不可用时只保留内存状态
  }
}

/**
 * 读取本地预设；首次运行/老数据升级时并入内置种子（只做一次，之后用户删除不再回填）。
 */
const readPresets = (): Preset[] => {
  const stored = parsePresets(localStorage.getItem(STORAGE_KEY))
  try {
    if (localStorage.getItem(SEED_KEY) === 'true') {
      return stored
    }
    const seeded = stored.some((preset) => preset.id === BUILTIN_PRESET_ID)
      ? stored
      : [BUILTIN_PRESET, ...stored]
    writePresets(seeded)
    localStorage.setItem(SEED_KEY, 'true')
    return seeded
  } catch {
    // localStorage 不可用：用代码默认值兜底
    return stored.length > 0 ? stored : [BUILTIN_PRESET]
  }
}

type PresetsState = {
  /** 全部本地预设（含内置种子，localStorage 持久化） */
  custom: Preset[]
}

export const usePresets = create<PresetsState>(() => ({ custom: readPresets() }))

export const findPreset = (id: string): Preset | undefined => {
  const found = usePresets.getState().custom.find((preset) => preset.id === id)
  // 兜底：存储被清空时仍能让「大肥鱼」按代码默认值生效
  return found ?? (id === BUILTIN_PRESET_ID ? BUILTIN_PRESET : undefined)
}

export const savePreset = async (input: { id?: string; name: string; system: string }) => {
  const name = input.name.trim()
  const system = input.system.trim()
  if (!name || !system) {
    return
  }
  const existing = usePresets.getState().custom.find((preset) => preset.id === input.id)
  const preset: Preset = {
    id: existing?.id ?? createId(),
    name,
    system,
    // 编辑内置预设保留徽标（仅展示用途；复制新建不带）
    ...(existing?.builtin ? { builtin: true } : {}),
  }
  const custom = existing
    ? usePresets.getState().custom.map((item) => (item.id === preset.id ? preset : item))
    : [...usePresets.getState().custom, preset]
  writePresets(custom)
  usePresets.setState({ custom })
}

export const deletePreset = async (id: string) => {
  if (id === BUILTIN_PRESET_ID) {
    return
  }
  const custom = usePresets.getState().custom.filter((preset) => preset.id !== id)
  writePresets(custom)
  usePresets.setState({ custom })
}
