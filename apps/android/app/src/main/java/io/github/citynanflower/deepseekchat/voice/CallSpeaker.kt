package io.github.citynanflower.deepseekchat.voice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 流式朗读器（对齐 Web voice/speaker.ts）：
 * - 回答文本边到达边按句切分，逐句请求 TTS（PCM 流）；
 * - 每句音频到达后立即写入 AudioTrack，句与句之间连续播放；
 * - 代码块不朗读（TTS 也会过滤，这里提前跳过，避免句读切进代码）；
 * - stop() 用于打断（barge-in）。
 */
class CallSpeaker(
    private val apiKey: String,
    private val voice: String,
    private val baseUrl: String = "https://api.deepseek.com",
    private val onStart: () -> Unit,
    private val onError: () -> Unit,
    private val onEnded: () -> Unit,
    /** 播放音量包络（PCM 块 RMS，约 15Hz）：驱动语音球「随说话变大变小」 */
    private val onLevel: (Float) -> Unit = {},
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lock = Any()
    private var fullText = ""
    private var processed = 0
    private var inCodeFence = false
    private val queue = ArrayDeque<String>()
    private var pumping = false
    private var ended = false
    private var completed = false
    private var started = false
    private var stopped = false
    private var player: PcmPlayer? = null

    /** 追加/更新完整回答文本（流式） */
    fun pushText(text: String) {
        if (stopped) return
        synchronized(lock) {
            fullText = text
            enqueue(takeSentences(final = false))
        }
        voidPump()
    }

    /** 回答结束：朗读剩余文本，播放完毕后回调 onEnded */
    fun finish() {
        if (stopped || completed) return
        synchronized(lock) {
            enqueue(takeSentences(final = true))
            ended = true
        }
        voidPump()
        maybeComplete()
    }

    /** 打断并释放音频资源（打断不算「播完」，不触发 onEnded） */
    fun stop() {
        if (stopped) return
        stopped = true
        scope.cancel()
        player?.stop()
        player = null
        synchronized(lock) {
            queue.clear()
            completed = true
        }
    }

    private fun voidPump() {
        if (pumping || stopped) return
        pumping = true
        scope.launch {
            try {
                while (true) {
                    val sentence = synchronized(lock) { queue.removeFirstOrNull() } ?: break
                    speakSentence(sentence)
                    if (stopped) break
                }
            } finally {
                pumping = false
                maybeComplete()
            }
        }
    }

    private fun maybeComplete() {
        synchronized(lock) {
            if (!ended || pumping || queue.isNotEmpty() || completed) return
            completed = true
        }
        if (!stopped) {
            // finish() 的全部句子已排队且队列为空：等播放器把剩余音频播完
            player?.finish() ?: onEnded()
        }
    }

    /** 从 fullText 的 processed 位置向后扫描，抽出完整句子（对齐 Web takeSentences） */
    private fun takeSentences(final: Boolean): List<String> {
        val segments = ArrayList<String>()
        var start = processed
        var index = processed
        while (index < fullText.length) {
            if (inCodeFence) {
                val close = fullText.indexOf("```", index)
                if (close == -1) {
                    processed = start
                    return segments
                }
                inCodeFence = false
                index = close + 3
                start = index
                continue
            }
            if (fullText.startsWith("```", index)) {
                val before = fullText.substring(start, index)
                if (isSpeakable(before)) segments.add(before)
                inCodeFence = true
                index += 3
                start = index
                continue
            }
            val char = fullText[index]
            val sentenceEnd = SENTENCE_END.contains(char)
            val paragraphEnd = char == '\n' && index + 1 < fullText.length && fullText[index + 1] == '\n'
            val tooLong = index + 1 - start >= MAX_SENTENCE_LENGTH
            if (sentenceEnd || paragraphEnd || tooLong) {
                var cut = index + 1
                if (tooLong && !sentenceEnd && !paragraphEnd) {
                    // 超长句优先在停顿标点处切开，避免读半句
                    val pause = fullText.lastIndexOf('，', index)
                    val pause2 = fullText.lastIndexOf('、', index)
                    val best = maxOf(pause, pause2)
                    if (best > start) cut = best + 1
                }
                val piece = fullText.substring(start, cut)
                if (isSpeakable(piece)) segments.add(piece)
                start = cut
                index = cut
                continue
            }
            index += 1
        }
        if (final) {
            val piece = fullText.substring(start)
            if (!inCodeFence && isSpeakable(piece)) segments.add(piece)
            processed = fullText.length
        } else {
            processed = start
        }
        return segments
    }

    private fun enqueue(segments: List<String>) {
        for (segment in segments) {
            val text = segment.trim()
            if (text.isNotEmpty()) queue.add(text)
        }
    }

    /** 合成一句并流式写入播放器 */
    private fun speakSentence(sentence: String) {
        if (stopped) return
        val player = synchronized(lock) {
            this.player ?: PcmPlayer().also { this.player = it }
        }
        try {
            val payload = JSONObject().apply {
                put("text", sentence)
                put("voice_id", voice)
                put("format", "pcm")
                put("filter_markdown", true)
            }
            val request = Request.Builder()
                .url("$baseUrl/v1/tools/tts")
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("TTS ${response.code}")
                val source = response.body?.source() ?: throw IOException(tr("TTS 响应体为空"))
                val buffer = ByteArray(TTS_CHUNK)
                while (!stopped) {
                    val read = source.read(buffer, 0, buffer.size)
                    if (read == -1) break
                    if (read > 0) {
                        player.push(if (read == buffer.size) buffer else buffer.copyOf(read))
                        // PCM16 LE 块 RMS → 播放音量包络
                        var sum = 0.0
                        var i = 0
                        while (i + 1 < read) {
                            val v = ((buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)).toShort() / 32768f
                            sum += v * v
                            i += 2
                        }
                        val n = read / 2
                        if (n > 0) onLevel(kotlin.math.sqrt(sum / n).toFloat())
                        if (!started) {
                            started = true
                            onStart()
                        }
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            if (!stopped) onError()
        }
    }

    companion object {
        /** 单句最大长度：过长会拉高首包等待，按停顿点切开 */
        const val MAX_SENTENCE_LENGTH = 120
        const val SENTENCE_END = "。！？!?；;…"

        /** 流式读取块大小（64ms @ 24kHz 16-bit） */
        private const val TTS_CHUNK = 3072

        private val SPEAKABLE = Regex("[\\p{L}\\p{N}]")
        fun isSpeakable(text: String): Boolean = SPEAKABLE.containsMatchIn(text)
    }
}
