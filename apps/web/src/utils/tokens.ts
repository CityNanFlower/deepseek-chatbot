import type { MessageUsage } from '../services/api/types.js'

/**
 * 紧凑数字（与 Android `formatTokens` 一致）：
 * <1000 原样；K 整数优先、否则一位小数；K→M、M→B 在四舍五入进位前切换，
 * 避免 999,950 显示成 1000.0K、999,995,000 显示成 1000.00M。
 */
export const formatCompactTokens = (value: number): string => {
  if (!Number.isFinite(value) || value <= 0) {
    return '0'
  }
  if (value >= 999_995_000) {
    return `${(value / 1_000_000_000).toFixed(2)}B`
  }
  if (value >= 999_500) {
    return `${(value / 1_000_000).toFixed(2)}M`
  }
  if (value >= 1_000) {
    const k = value / 1_000
    return Math.abs(k - Math.round(k)) < 0.05
      ? `${Math.round(k)}K`
      : `${k.toFixed(1)}K`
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
