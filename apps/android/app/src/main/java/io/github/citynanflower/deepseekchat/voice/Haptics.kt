package io.github.citynanflower.deepseekchat.voice

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 移动端震动反馈（对齐 Web services/haptics.ts 的模式与节奏）。
 *
 * 设计原则：
 * - 只表达「操作已生效/需要留意」，不为每个 hover/滚动触发；
 * - 轻操作短震（tap/select/send），状态变化用双/三连短震区分；
 * - 受设置项开关控制（设置 → 应用 → 震动反馈，默认开启）。
 */
enum class HapticPattern(val timings: LongArray, val amplitudes: IntArray) {
    /** 普通按钮/开关：极短 */
    Tap(longArrayOf(0, 8), intArrayOf(0, 160)),

    /** 选中项切换（模式卡/分段 tab/列表项） */
    Select(longArrayOf(0, 10), intArrayOf(0, 180)),

    /** 发送消息成功 */
    Send(longArrayOf(0, 12), intArrayOf(0, 200)),

    /** 完成（复制成功、整理完成、语音识别成功） */
    Success(longArrayOf(0, 10, 40, 18), intArrayOf(0, 180, 0, 220)),

    /** 需要留意但非错误（取消发送、上滑取消） */
    Warning(longArrayOf(0, 18, 60, 18), intArrayOf(0, 220, 0, 220)),

    /** 失败（请求失败、录音失败） */
    Error(longArrayOf(0, 26, 50, 26, 50, 40), intArrayOf(0, 255, 0, 220, 0, 255)),

    /** 触屏长按已触发 */
    LongPress(longArrayOf(0, 18), intArrayOf(0, 220)),

    /** 语音通话收到新回答 */
    Receive(longArrayOf(0, 8, 50, 8), intArrayOf(0, 160, 0, 200)),

    /** 语音通话开始 */
    CallStart(longArrayOf(0, 12, 60, 12), intArrayOf(0, 200, 0, 200)),

    /** 语音通话结束 */
    CallEnd(longArrayOf(0, 10, 40, 10), intArrayOf(0, 180, 0, 160)),
}

object DsHaptics {

    /** 触发震动；设置关闭时无操作 */
    fun perform(context: Context, pattern: HapticPattern, enabled: Boolean) {
        if (!enabled) return
        try {
            val vibrator = vibratorOf(context) ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(VibrationEffect.createWaveform(pattern.timings, pattern.amplitudes, -1))
        } catch (_: Exception) {
            // 震动只是增强，不影响主流程。
        }
    }

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
