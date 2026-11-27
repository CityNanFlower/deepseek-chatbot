package io.github.citynanflower.deepseekchat.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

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
                val record = acquire()
                if (current != generation) {
                    releaseAudio(record)
                    false
                } else {
                    audio = record
                    worker = Thread { loop(current, record) }.also { it.start() }
                    enabled = true
                    resetUtterance()
                    // 播放回答时不要把开头当成 barge-in
                    ignoreStartUntil = System.currentTimeMillis() + 100
                    true
                }
            } catch (error: Throwable) {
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
    private fun acquire(): AudioRecord {
        val minBuffer = AudioRecord.getMinBufferSize(
            WavEncoder.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) throw IllegalStateException("AudioRecord 不可用")
        val bufferBytes = maxOf(minBuffer * 4, READ_CHUNK * 2 * 8)
        // VOICE_COMMUNICATION 打开回声消除（播放 TTS 时抑制回声误触发）；
        // 不支持时退回 MIC。
        var record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                WavEncoder.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (error: Throwable) {
            null
        }
        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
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
            throw SecurityException("无法访问麦克风")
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
        synchronized(lock) {
            if (level >= threshold) {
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
        private const val READ_CHUNK = 2048
        private const val PREROLL_MS = 320
        private const val MIN_SPEECH_MS = 300
        private const val SILENCE_MS = 900
        private const val MAX_UTTERANCE_MS = 30_000

        private fun sqrtOf(value: Double): Float = kotlin.math.sqrt(value).toFloat()
    }
}
