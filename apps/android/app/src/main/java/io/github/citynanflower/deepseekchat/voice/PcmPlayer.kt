package io.github.citynanflower.deepseekchat.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * 流式裸 PCM 播放器（24kHz / 单声道 / 16-bit LE，对齐 Web readAloud.ts / speaker.ts）：
 * - 音频块到达即写入 AudioTrack，AudioTrack 内部队列按时间轴连续播放；
 * - finish() 等待剩余音频播完；stop() 立即打断（barge-in）。
 */
class PcmPlayer {
    var onPlaybackEnded: (() -> Unit)? = null

    private val track: AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(TTS_SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setTransferMode(AudioTrack.MODE_STREAM)
        .setBufferSizeInBytes(bufferBytes())
        .build()

    @Volatile private var stopped = false
    @Volatile private var finished = false
    /** 已写入的帧数（1 帧 = 2 字节） */
    private var writtenFrames = 0L
    private var pendingOdd: Byte = 0
    private var hasOdd = false
    private var watcher: Thread? = null

    val isStopped: Boolean get() = stopped

    private fun bufferBytes(): Int {
        val min = AudioTrack.getMinBufferSize(
            TTS_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        return maxOf(min * 4, TTS_SAMPLE_RATE * 2) // ≥1s 缓冲
    }

    init {
        track.play()
    }

    /** 追加一段 PCM；奇数字节保留到下一次 */
    fun push(bytes: ByteArray) {
        if (stopped) return
        var payload = bytes
        if (hasOdd) {
            payload = ByteArray(bytes.size + 1)
            payload[0] = pendingOdd
            System.arraycopy(bytes, 0, payload, 1, bytes.size)
            hasOdd = false
        }
        val usable = payload.size - (payload.size and 1)
        if (usable < payload.size) {
            pendingOdd = payload[payload.size - 1]
            hasOdd = true
        }
        if (usable <= 0) return
        var offset = 0
        while (offset < usable && !stopped) {
            val wrote = track.write(payload, offset, usable - offset, AudioTrack.WRITE_BLOCKING)
            if (wrote <= 0) break
            offset += wrote
            writtenFrames += wrote / 2
        }
    }

    /** 回答结束：标记尾部；播完后回调 onPlaybackEnded（stop 之前只回调一次） */
    fun finish() {
        if (finished) return
        finished = true
        watcher = Thread {
            try {
                if (hasOdd) {
                    track.write(byteArrayOf(pendingOdd, 0), 0, 2, AudioTrack.WRITE_BLOCKING)
                    hasOdd = false
                    writtenFrames += 1
                }
                while (!stopped && track.playbackHeadPosition < writtenFrames) {
                    Thread.sleep(40)
                }
            } catch (_: InterruptedException) {
            }
            if (!stopped) {
                onPlaybackEnded?.invoke()
            }
        }.also { it.start() }
    }

    /** 打断并释放音频资源 */
    fun stop() {
        if (stopped) return
        stopped = true
        watcher?.interrupt()
        try {
            track.pause()
            track.flush()
        } catch (_: IllegalStateException) {
        }
        try {
            track.stop()
        } catch (_: IllegalStateException) {
        }
        track.release()
    }

    companion object {
        /** TTS 输出的裸 PCM 参数：24kHz、单声道、16-bit 小端 */
        const val TTS_SAMPLE_RATE = 24_000
    }
}
