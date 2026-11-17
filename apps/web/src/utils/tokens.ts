import type { MessageUsage } from '../services/api/types.js'

/** 紧凑数字：1,234 → 1.2K；41,500,000 → 41.5M；用于消息 token 与状态卡 */
export const formatCompactTokens = (value: number): string => {
  if (!Number.isFinite(value) || value <= 0) {
    return '0'
  }
  const format = (scaled: number, digits: number) => scaled.toFixed(digits).replace(/\.0+$/, '')
  if (value >= 1_000_000) {
    return `${format(value / 1_000_000, value >= 10_000_000 ? 1 : 2)}M`
  }
  if (value >= 1_000) {
    return `${format(value / 1_000, 1)}K`
  }
  return String(Math.round(value))
}

/** 一轮请求的实际输入（未命中 + 缓存创建 + 缓存命中） */
export const usageInputTokens = (usage: MessageUsage): number =>
  usage.input_tokens + usage.cache_creation_input_tokens + usage.cache_read_input_tokens

/** 这一轮的 token 总量（输入 + 输出） */
export const usageTotalTokens = (usage: MessageUsage): number =>
  usageInputTokens(usage) + usage.output_tokens

/** 缓存命中率（0–100 的整数） */
export const usageCacheRate = (usage: MessageUsage): number => {
  const input = usageInputTokens(usage)
  return input > 0 ? Math.round((usage.cache_read_input_tokens / input) * 100) : 0
}
