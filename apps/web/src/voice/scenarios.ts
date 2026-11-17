import type { TranslationKey } from '../i18n/index.js'

/**
 * 语音通话情景（顶部「选择情景」）：
 * - 只对语音轮生效；通过 system 尾注注入，不写入会话快照；
 * - 自由聊天不附加任何提示。
 */
export type VoiceScenarioId = 'free' | 'interview' | 'debate' | 'interpretation' | 'english'

export type VoiceScenario = {
  id: VoiceScenarioId
  labelKey: TranslationKey
  descKey: TranslationKey
  /** 追加到 system 末尾的情景指令；空串 = 不附加 */
  prompt: string
}

export const VOICE_SCENARIOS: readonly VoiceScenario[] = [
  {
    id: 'free',
    labelKey: 'voiceCallScenarioFree',
    descKey: 'voiceCallScenarioFreeDesc',
    prompt: '',
  },
  {
    id: 'interview',
    labelKey: 'voiceCallScenarioInterview',
    descKey: 'voiceCallScenarioInterviewDesc',
    prompt:
      '当前是语音模拟面试场景。你扮演一位专业、友善的面试官，围绕用户的目标岗位进行一问一答。每次只问一个清晰的问题；用户回答后先给一句简短反馈，再追问或切换到下一个问题。不要一次列出整套问题。',
  },
  {
    id: 'debate',
    labelKey: 'voiceCallScenarioDebate',
    descKey: 'voiceCallScenarioDebateDesc',
    prompt:
      '当前是语音辩论场景。你扮演用户的辩论对手：先明确用户立场，再用有条理的反驳与追问检验其论证；观点要具体、有例子，避免人身攻击。每次发言控制在几句话内，并主动邀请用户回应。',
  },
  {
    id: 'interpretation',
    labelKey: 'voiceCallScenarioInterpretation',
    descKey: 'voiceCallScenarioInterpretationDesc',
    prompt:
      '当前是语音同声传译场景。用户说出中文或英文后，你只输出对应另一种语言的流畅译文，不解释、不评论、不补充内容。若用户一句话中包含两种语言，按主要语言翻译成另一种语言。',
  },
  {
    id: 'english',
    labelKey: 'voiceCallScenarioEnglish',
    descKey: 'voiceCallScenarioEnglishDesc',
    prompt:
      '当前是英语口语陪练场景。你扮演耐心的英语母语陪练：用自然、简短的英文回应用户，并在每轮末尾用中文给出一处最值得改进的表达（语法/用词/地道度），然后继续对话。难度跟随用户水平。',
  },
]

export const getVoiceScenario = (id: VoiceScenarioId): VoiceScenario =>
  VOICE_SCENARIOS.find((scenario) => scenario.id === id) ?? VOICE_SCENARIOS[0]

/** 通话请求的 system 尾注；自由聊天返回 undefined */
export const scenarioSystemSuffix = (id: VoiceScenarioId): string | undefined => {
  const prompt = getVoiceScenario(id).prompt
  return prompt || undefined
}

export const isVoiceScenarioId = (value: unknown): value is VoiceScenarioId =>
  VOICE_SCENARIOS.some((scenario) => scenario.id === value)
