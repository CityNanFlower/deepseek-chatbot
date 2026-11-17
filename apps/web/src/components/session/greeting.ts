import type { TranslationKey } from '../../i18n/index.js'

const HELLO: TranslationKey[] = [
  'greetingHello1',
  'greetingHello2',
  'greetingHello3',
  'greetingHello4',
]
const WELCOME_BACK: TranslationKey[] = ['greetingWelcomeBack1', 'greetingWelcomeBack2']
const LATE_NIGHT: TranslationKey[] = ['greetingLateNight1', 'greetingLateNight2']

const timeGreeting = (hour: number): TranslationKey => {
  if (hour < 12) {
    return 'greetingMorning'
  }
  if (hour < 18) {
    return 'greetingAfternoon'
  }
  return 'greetingEvening'
}

/** 欢迎语随机取一条：深夜用专属池；其余为时段问候 + 通用问候，有历史会话时加入欢迎回来。 */
export const pickGreetingKey = (hasHistory: boolean, now = new Date()): TranslationKey => {
  const hour = now.getHours()
  const pool =
    hour >= 23 || hour < 5
      ? LATE_NIGHT
      : [timeGreeting(hour), ...HELLO, ...(hasHistory ? WELCOME_BACK : [])]
  return pool[Math.floor(Math.random() * pool.length)]
}
