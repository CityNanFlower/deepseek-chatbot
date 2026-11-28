package io.github.citynanflower.deepseekchat.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 语音通话的连续录音 + VAD（对齐 Web voice/continuousRecorder.ts）：
 * - 只获取一次麦克风，持续监听；检测到一段话结束（静音）就产出一个 WAV 片段交给 ASR；
 * - 回答播放期间保持监听，用户开口即可触发 barge-in（onSpeechStart）；
 * - 关闭麦克风时释放音轨（不偷偷录音），重新打开时重新获取；
 * - 预录 320ms 缓冲，避免把第一个字切掉。
 *
 * @param onUtterance 一段话结束（静音断句）后产出 WAV
 * @param onSpeechStart 检测到用户开口（每个片段最多一次）；用于打断回答
 * @param onLevel 实时音量（归一化 RMS），用于 UI 波纹
 * @param onError 麦克风获取失败
 */
class ContinuousRecorder(
    private val onUtterance: (ByteArray) -> Unit,
    private val onSpeechStart: () -> Unit,
    private val onLevel: (Float) -> Unit,
    private val onError: () -> Unit,
) {
    @Volatile private var enabled = false
    @Volatile private var generation = 0
    @Volatile private var threshold = SPEECH_RMS
    /** 环境噪声基线（RMS 的 EMA）；聆听期阈值 = max(0.006, min(基线×3, threshold)) */
    @Volatile private var noiseFloor = 0.01f
    private var audio: AudioRecord? = null
    private var worker: Thread? = null

    /** 开/关麦克风；返回最终状态（权限失败时 false） */
    @Synchronized
    fun setEnabled(next: Boolean): Boolean {
        if (next == enabled) return enabled
        if (next) {
            generation += 1
            val current = generation
            return try {
                var record = acquire(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                var src = "VC"
                if (current == generation) {
                    // 静音音源探测：部分真机 VOICE_COMMUNICATION 初始化成功但几乎无声
                    //（AEC 未随通话模式启用），VAD 永远触不到——自动回退 MIC
                    val probe = probeLevel(record)
                    if (probe >= 0f && probe < 0.0008f) {
                        android.util.Log.d("VoiceVAD", "VC source near-silent (max=%.5f), falling back to MIC".format(probe))
                        releaseAudio(record)
                        record = acquire(MediaRecorder.AudioSource.MIC)
                        src = "MIC"
                    }
                }
                if (current != generation) {
                    releaseAudio(record)
                    false
                } else {
                    sourceTag = src
                    audio = record
                    worker = Thread { loop(current, record) }.also { it.start() }
                    enabled = true
                    resetUtterance()
                    // 播放回答时不要把开头当成 barge-in
                    ignoreStartUntil = System.currentTimeMillis() + 100
                    true
                }
            } catch (error: Throwable) {
                android.util.Log.d("VoiceVAD", "acquire failed: ${error.message}")
                enabled = false
                onError()
                false
            }
        } else {
            generation += 1
            enabled = false
            stopLocked()
            return false
        }
    }

    /** 探测音源电平（~1.2s 内的最大 RMS）；读出的数据丢弃，正式录音从 loop 开始 */
    private fun probeLevel(record: AudioRecord): Float {
        if (record.state != AudioRecord.STATE_INITIALIZED) return -1f
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) record.startRecording()
        val buf = ShortArray(READ_CHUNK)
        var max = 0f
        val deadline = System.currentTimeMillis() + 1200
        while (System.currentTimeMillis() < deadline) {
            val n = record.read(buf, 0, buf.size)
            if (n <= 0) continue
            var sum = 0.0
            for (i in 0 until n) {
                val v = buf[i] / 32768f
                sum += v * v
            }
            val level = sqrtOf(sum / n)
            if (level > max) max = level
        }
        return max
    }

    /** 播放回答时调高阈值，避免把 TTS 当成用户说话 */
    fun setThreshold(value: Float) {
        threshold = value
    }

    val isEnabled: Boolean get() = enabled

    /** 释放麦克风 */
    @Synchronized
    fun stop() {
        generation += 1
        enabled = false
        stopLocked()
    }

    // ---------------------------------------------------------------------
    // 内部
    // ---------------------------------------------------------------------

    private val preroll = ArrayList<ShortArray>()
    private var prerollLength = 0
    private val chunks = ArrayList<ShortArray>()
    private var length = 0
    private var speaking = false
    private var speechStartedAt = 0L
    private var lastVoiceAt = 0L
    @Volatile private var ignoreStartUntil = 0L
    @Volatile private var sourceTag = "VC"
    @Volatile private var lastLogAt = 0L

    private val lock = Any()

    private fun resetUtterance() {
        synchronized(lock) {
            speaking = false
            chunks.clear()
            length = 0
            preroll.clear()
            prerollLength = 0
            speechStartedAt = 0
            lastVoiceAt = 0
        }
    }

    private fun stopLocked() {
        val current = audio
        audio = null
        releaseAudio(current)
        worker?.join(200)
        worker = null
        resetUtterance()
    }

    private fun releaseAudio(record: AudioRecord?) {
        if (record == null) return
        try {
            record.stop()
        } catch (_: IllegalStateException) {
        }
        record.release()
    }

    @SuppressLint("MissingPermission")
    private fun acquire(source: Int): AudioRecord {
        val minBuffer = AudioRecord.getMinBufferSize(
            WavEncoder.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) throw IllegalStateException(tr("AudioRecord 不可用"))
        val bufferBytes = maxOf(minBuffer * 4, READ_CHUNK * 2 * 8)
        // VOICE_COMMUNICATION 打开回声消除（播放 TTS 时抑制回声误触发）；
        // 初始化失败时退回 MIC（静音音源由 setEnabled 的电平探测回退）。
        var record = try {
            AudioRecord(
                source,
                WavEncoder.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (error: Throwable) {
            null
        }
        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            if (source == MediaRecorder.AudioSource.MIC) {
                record?.release()
                throw SecurityException(tr("无法访问麦克风"))
            }
            record?.release()
            record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                WavEncoder.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw SecurityException(tr("无法访问麦克风"))
        }
        record.startRecording()
        return record
    }

    private fun loop(generation: Int, record: AudioRecord) {
        val buffer = ShortArray(READ_CHUNK)
        while (generation == this.generation && record === audio) {
            val read = record.read(buffer, 0, buffer.size)
            if (read <= 0) continue
            onAudio(buffer, read)
        }
    }

    private fun onAudio(buffer: ShortArray, read: Int) {
        var sum = 0.0
        for (i in 0 until read) {
            val v = buffer[i] / 32768f
            sum += v * v
        }
        val level = sqrtOf(sum / read)
        onLevel(level)
        val time = System.currentTimeMillis()
        // 电平诊断日志（500ms 一次）：真机不识别时 adb logcat -s VoiceVAD 可直接看电平/阈值
        if (time - lastLogAt > 500) {
            lastLogAt = time
            android.util.Log.d(
                "VoiceVAD",
                "src=%s level=%.4f thr=%.4f noise=%.4f speaking=%b".format(sourceTag, level, threshold, noiseFloor, speaking),
            )
        }
        synchronized(lock) {
            // 自适应阈值：真机麦克风经 VOICE_COMMUNICATION/AEC 后音量常被压得很低，
            // 固定 0.022 会永远达不到（用户反馈「识别不了说话」）。
            // 聆听期阈值 = 噪声基线 × 3（夹在 0.006 ~ threshold 之间），随环境自动抬升/回落；
            // 播放期（threshold 被调到 SPEAKING_RMS）保持固定高阈值防回声误触发。
            val effective = if (threshold >= SPEAKING_RMS) {
                threshold
            } else {
                (noiseFloor * 3f).coerceIn(0.006f, threshold)
            }
            if (level >= effective) {
                lastVoiceAt = time
                if (!speaking) {
                    speaking = true
                    speechStartedAt = time
                    chunks.clear()
                    chunks.addAll(preroll)
                    length = prerollLength
                    preroll.clear()
                    prerollLength = 0
                    if (time >= ignoreStartUntil) {
                        onSpeechStart()
                    }
                }
                chunks.add(buffer.copyOf(read))
                length += read
            } else if (speaking) {
                chunks.add(buffer.copyOf(read))
                length += read
            } else {
                // 非说话期更新噪声基线（EMA）：说话期不更新，避免间隙把基线抬高
                noiseFloor = noiseFloor * 0.97f + level * 0.03f
                // 预录缓冲
                preroll.add(buffer.copyOf(read))
                prerollLength += read
                val keep = (PREROLL_MS / 1000.0 * WavEncoder.SAMPLE_RATE).toInt()
                while (prerollLength > keep && preroll.size > 1) {
                    val removed = preroll.removeAt(0)
                    prerollLength -= removed.size
                }
            }
            if (speaking) {
                val duration = (length.toDouble() / WavEncoder.SAMPLE_RATE) * 1000
                if (time - lastVoiceAt >= SILENCE_MS || duration >= MAX_UTTERANCE_MS) {
                    finalizeUtterance()
                }
            }
        }
    }

    private fun finalizeUtterance() {
        val speakMs = if (lastVoiceAt > speechStartedAt) lastVoiceAt - speechStartedAt else 0
        if (speakMs >= MIN_SPEECH_MS && length > 0) {
            val wav = WavEncoder.encode(chunks, length)
            if (wav != null) onUtterance(wav)
        }
        speaking = false
        chunks.clear()
        length = 0
        preroll.clear()
        prerollLength = 0
        speechStartedAt = 0
        lastVoiceAt = 0
    }

    companion object {
        /** 默认说话阈值（归一化 RMS） */
        const val SPEECH_RMS = 0.022f
        /** 回答播放期间的阈值（由调用方设置） */
        const val SPEAKING_RMS = 0.06f
        // 64ms 块粒度：起音检测最多延迟 64ms（2048 块是 128ms，轻声短语易被块平均稀释）
        private const val READ_CHUNK = 1024
        private const val PREROLL_MS = 320
        private const val MIN_SPEECH_MS = 300
        // 600ms 静音断句（原 900ms：说完要等近 1 秒才开始识别，是「不能及时识别」的最大固定延迟）
        private const val SILENCE_MS = 600
        private const val MAX_UTTERANCE_MS = 30_000

        private fun sqrtOf(value: Double): Float = kotlin.math.sqrt(value).toFloat()
    }
}
