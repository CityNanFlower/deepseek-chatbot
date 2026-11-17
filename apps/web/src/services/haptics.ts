import { useSettings } from './settings.js'

/**
 * 移动端震动反馈（#29）。
 *
 * 设计原则：
 * - 只表达「操作已生效/需要留意」，不为每个 hover/滚动触发；
 * - 轻操作短震（tap/select/send），状态变化用双/三连短震区分；
 * - 受设置项开关控制（移动端设置 → 应用 → 震动反馈，默认开启）；
 * - 浏览器不支持（iOS Safari）或用户关闭时静默跳过，不抛错。
 */
export type HapticPattern =
  /** 普通按钮/开关：极短 */
  | 'tap'
  /** 选中项切换（模式卡/分段 tab/列表项） */
  | 'select'
  /** 发送消息成功 */
  | 'send'
  /** 完成（复制成功、整理完成、语音识别成功） */
  | 'success'
  /** 需要留意但非错误（取消发送、上滑取消） */
  | 'warning'
  /** 失败（请求失败、录音失败） */
  | 'error'
  /** 触屏长按已触发 */
  | 'longPress'
  /** 语音通话收到新回答 */
  | 'receive'
  /** 语音通话开始/结束 */
  | 'callStart'
  | 'callEnd'

const PATTERNS: Record<HapticPattern, number | number[]> = {
  tap: 8,
  select: 10,
  send: 12,
  success: [10, 40, 18],
  warning: [18, 60, 18],
  error: [26, 50, 26, 50, 40],
  longPress: 18,
  receive: [8, 50, 8],
  callStart: [12, 60, 12],
  callEnd: [10, 40, 10],
}

/** 触发震动；设置关闭或浏览器不支持时无操作 */
export const haptic = (pattern: HapticPattern) => {
  if (!useSettings.getState().haptics) {
    return
  }
  try {
    navigator.vibrate?.(PATTERNS[pattern])
  } catch {
    // 部分浏览器在无用户手势时拒绝调用；震动只是增强，不影响主流程。
  }
}
