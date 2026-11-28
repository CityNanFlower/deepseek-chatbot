package io.github.citynanflower.deepseekchat.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 语音输入的一次性录音（对齐 Web services/speech/recorder.ts）：
 * - AudioRecord 16kHz 单声道采集 PCM；
 * - 录满 120 秒触发 onLimit，由调用方决定何时 stop；
 * - stop() 返回 WAV（未采到声音返回 null），cancel() 释放麦克风；
 * - 频谱分析共享同一份 PCM 窗口（SpectrumAnalyzer）。
 */
class VoiceRecorder private constructor(
    private val audio: AudioRecord,
    private val onLimit: () -> Unit,
) {
    private val thread = Thread(::recordLoop, "voice-input-record")
    @Volatile private var released = false
    @Volatile private var limited = false

    private val chunks = ArrayList<ShortArray>()
    private var totalSamples = 0
    private val spectrum = SpectrumAnalyzer(BAR_COUNT)

    val analyser: SpectrumAnalyzer get() = spectrum

    private fun recordLoop() {
        val buffer = ShortArray(BUFFER_SIZE)
        while (!released) {
            val read = audio.read(buffer, 0, buffer.size)
            if (read <= 0) continue
            if (limited) continue
            spectrum.push(buffer, 0, read)
            chunks.add(buffer.copyOf(read))
            totalSamples += read
            if (totalSamples >= WavEncoder.MAX_SECONDS * WavEncoder.SAMPLE_RATE) {
                limited = true
                onLimit()
            }
        }
    }

    /** 停止录音并返回 WAV；没有采到声音时返回 null */
    fun stop(): ByteArray? {
        release()
        return WavEncoder.encode(chunks, totalSamples)
    }

    /** 放弃录音，释放麦克风 */
    fun cancel() {
        release()
    }

    private fun release() {
        if (released) return
        released = true
        try {
            audio.stop()
        } catch (_: IllegalStateException) {
        }
        audio.release()
        // 循环退出靠 released 标志；join 一下避免线程悬挂
        thread.join(200)
    }

    companion object {
        private const val BUFFER_SIZE = 2048
        const val BAR_COUNT = 60

        /**
         * 开始录音；到达时长上限时调用 onLimit。
         * 权限被拒 / 无麦克风时抛 SecurityException 或 IllegalStateException。
         */
        @SuppressLint("MissingPermission")
        fun start(onLimit: () -> Unit): VoiceRecorder {
            val minBuffer = AudioRecord.getMinBufferSize(
                WavEncoder.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) {
                throw IllegalStateException(tr("AudioRecord 不可用"))
            }
            // VOICE_COMMUNICATION 打开系统回声消除/降噪（对齐 Web getUserMedia 的约束）；
            // 部分设备不支持时退回 MIC。
            val source = try {
                val candidate = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    WavEncoder.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer * 4, BUFFER_SIZE * 2 * 10),
                )
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    candidate
                } else {
                    candidate.release()
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        WavEncoder.SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuffer * 4, BUFFER_SIZE * 2 * 10),
                    )
                }
            } catch (error: Exception) {
                throw error
            }
            if (source.state != AudioRecord.STATE_INITIALIZED) {
                source.release()
                throw SecurityException(tr("无法访问麦克风"))
            }
            source.startRecording()
            val recorder = VoiceRecorder(source, onLimit)
            recorder.thread.start()
            return recorder
        }
    }
}
