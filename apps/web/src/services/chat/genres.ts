import type { TranslationKey } from '../../i18n/index.js'

/**
 * 体裁预设（#4，decisions §2 创作模式 UI 增项）：
 * 只影响创作模式请求的 system 尾注，不改变历史消息；`free` 不追加任何指令。
 */
export type GenreId = 'free' | 'novel' | 'essay' | 'poetry' | 'script' | 'copy'

export type GenreProfile = {
  id: GenreId
  labelKey: TranslationKey
  /** 追加到 system 的写作指令；free 为 null */
  directive: string | null
}

export const GENRES: Record<GenreId, GenreProfile> = {
  free: { id: 'free', labelKey: 'genreFreeName', directive: null },
  novel: {
    id: 'novel',
    labelKey: 'genreNovelName',
    directive:
      '【体裁：小说/网文】以小说笔法写作：场景与对话优先，动作与细节推进情节；开头三句内建立钩子与冲突；避免大段设定灌输；对话贴合人物身份；每段只做一件事，节奏紧凑。',
  },
  essay: {
    id: 'essay',
    labelKey: 'genreEssayName',
    directive:
      '【体裁：散文】以散文笔法写作：以具体意象与个人视角展开，语言克制、有呼吸感；少用排比与空泛抒情；段落之间用意象或时间线自然衔接。',
  },
  poetry: {
    id: 'poetry',
    labelKey: 'genrePoetryName',
    directive:
      '【体裁：诗歌】以诗的语言写作：意象先行、含蓄留白；控制分行与节奏，避免直白说理与堆砌形容词；需要起承转合，结尾有余味。',
  },
  script: {
    id: 'script',
    labelKey: 'genreScriptName',
    directive:
      '【体裁：剧本】以剧本格式写作：场景标题（地点/时间）+ 动作描述 + 角色对白；只写镜头能拍到与听到的内容，不写内心独白；对白简洁、有潜台词。',
  },
  copy: {
    id: 'copy',
    labelKey: 'genreCopyName',
    directive:
      '【体裁：文案】以商业文案写作：先给一句抓人的主张，再给 2–3 条可感知的支撑理由；短句、动词开头；避免空洞形容词与夸大承诺；按需要给出多个版本备选。',
  },
}

export const GENRE_ORDER: readonly GenreId[] = [
  'free',
  'novel',
  'essay',
  'poetry',
  'script',
  'copy',
]

export const isGenreId = (value: unknown): value is GenreId =>
  typeof value === 'string' && Object.hasOwn(GENRES, value)

/** 创作模式 system 的体裁尾注；free 或未知值返回空串 */
export const genreDirective = (genreId: GenreId | undefined): string =>
  (genreId && isGenreId(genreId) ? GENRES[genreId].directive : null) ?? ''
