import type { MessageUsage } from './api/types.js'

/** 官方计费时段：高峰 = 周一至周五 09:00–12:00 / 14:00–18:00（北京时间），其余为空闲。 */
export type PricePeriod = 'peak' | 'offPeak'

/** 元 / 百万 tokens。 */
export type TokenRate = {
  cacheHit: number
  cacheMiss: number
  output: number
}

export type UsageCost = {
  cacheHitTokens: number
  cacheMissTokens: number
  outputTokens: number
  period: PricePeriod
  rate: TokenRate
  cacheHitAmount: number
  cacheMissAmount: number
  outputAmount: number
  total: number
}

/** 对齐官方 2.10.0 额度面板（2026-11）：flash 高峰 0.04 / 2 / 8，空闲五折；pro 未公布，按 flash 2× 估算。 */
const FLASH_PEAK: TokenRate = { cacheHit: 0.04, cacheMiss: 2, output: 8 }
const PRO_PEAK: TokenRate = { cacheHit: 0.08, cacheMiss: 4, output: 16 }

const isPro = (model: string | null | undefined) => (model ?? '').includes('pro')

const half = (rate: TokenRate): TokenRate => ({
  cacheHit: rate.cacheHit / 2,
  cacheMiss: rate.cacheMiss / 2,
  output: rate.output / 2,
})

/** 按北京时间判断峰/闲（未内置法定节假日表，节假日官方按空闲计）。 */
export const pricePeriodAt = (atMillis: number): PricePeriod => {
  const beijing = new Date(atMillis + 8 * 60 * 60 * 1000)
  const day = beijing.getUTCDay()
  if (day === 0 || day === 6) {
    return 'offPeak'
  }
  const hour = beijing.getUTCHours()
  return (hour >= 9 && hour < 12) || (hour >= 14 && hour < 18) ? 'peak' : 'offPeak'
}

export const peakRate = (model: string | null | undefined): TokenRate =>
  isPro(model) ? PRO_PEAK : FLASH_PEAK

/** 单轮费用：cache_read 按命中价；input（未命中）+ cache_creation 按未命中价；输出单独计价。 */
export const usageCost = (
  usage: MessageUsage,
  model: string | null | undefined,
  atMillis: number
): UsageCost => {
  const period = pricePeriodAt(atMillis)
  const peak = peakRate(model)
  const rate = period === 'offPeak' ? half(peak) : peak
  const cacheHitTokens = usage.cache_read_input_tokens
  const cacheMissTokens = usage.input_tokens + usage.cache_creation_input_tokens
  const outputTokens = usage.output_tokens
  const amount = (tokens: number, price: number) => (tokens / 1_000_000) * price
  const cacheHitAmount = amount(cacheHitTokens, rate.cacheHit)
  const cacheMissAmount = amount(cacheMissTokens, rate.cacheMiss)
  const outputAmount = amount(outputTokens, rate.output)
  return {
    cacheHitTokens,
    cacheMissTokens,
    outputTokens,
    period,
    rate,
    cacheHitAmount,
    cacheMissAmount,
    outputAmount,
    total: cacheHitAmount + cacheMissAmount + outputAmount,
  }
}

export type CumulativeCost = {
  total: number
  peakTotal: number
  offPeakTotal: number
  cacheHitTokens: number
  cacheMissTokens: number
  outputTokens: number
}

/** 会话累计：每条回答按各自发生时刻的峰/闲价分别计价后求和 */
export const sessionCost = (
  messages: {
    usage?: MessageUsage
    createdAt: number
    model?: string | null
  }[]
): CumulativeCost => {
  let total = 0
  let peakTotal = 0
  let offPeakTotal = 0
  let cacheHitTokens = 0
  let cacheMissTokens = 0
  let outputTokens = 0
  for (const message of messages) {
    if (!message.usage) {
      continue
    }
    const cost = usageCost(message.usage, message.model, message.createdAt)
    total += cost.total
    if (cost.period === 'peak') {
      peakTotal += cost.total
    } else {
      offPeakTotal += cost.total
    }
    cacheHitTokens += cost.cacheHitTokens
    cacheMissTokens += cost.cacheMissTokens
    outputTokens += cost.outputTokens
  }
  return { total, peakTotal, offPeakTotal, cacheHitTokens, cacheMissTokens, outputTokens }
}

/** 金额：最多 6 位小数，去掉多余的 0（官方面板 8 位，这里保留可读精度） */
export const formatMoney = (value: number): string => {
  if (!Number.isFinite(value) || value <= 0) {
    return '0'
  }
  return value.toFixed(6).replace(/0+$/, '').replace(/\.$/, '')
}

/** 单价：0.04 / 1 / 8 这类短格式 */
export const formatPrice = (value: number): string =>
  value.toFixed(2).replace(/0+$/, '').replace(/\.$/, '')
