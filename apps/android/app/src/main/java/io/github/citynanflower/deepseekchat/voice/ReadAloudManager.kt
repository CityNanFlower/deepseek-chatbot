package io.github.citynanflower.deepseekchat.voice

import io.github.citynanflower.deepseekchat.api.ApiException
import io.github.citynanflower.deepseekchat.api.DeepSeekClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * 朗读：同一时间只读一条回复（对齐 Web services/speech/readAloud.ts）。
 *
 * 有缓存时直接读本地 WAV；没有缓存时请求 TTS 的裸 PCM 流，边收边播、同时写缓存。
 * 用户停止/切换消息后，已发起的请求会在后台继续收完（上限 60s / 64 MiB）并落盘，
 * 因为 TTS 按字符计费、取消不退款；收尾完成后下次朗读直接命中缓存。
 */
data class ReadAloudState(
    /** 正在朗读的回复 id */
    val messageId: String? = null,
    val playing: Boolean = false,
)

class ReadAloudManager(
    private val client: DeepSeekClient,
    private val cache: TtsCache,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(ReadAloudState())
    val state: StateFlow<ReadAloudState> = _state.asStateFlow()

    private var current: Session? = null
    private var voice: String = "stella"

    init {
        // 清理上次进程被杀留下的半包；LRU 超限也在这里收敛一次
        scope.launch { cache.sweepTemp() }
    }

    fun updateVoice(value: String) {
        voice = value
    }

    class Session internal constructor(
        val player: PcmPlayer,
        initialJob: Job,
    ) {
        /** false = 用户已停止播放；网络流仍可继续收尾写缓存 */
        @Volatile internal var playback = true

        /** 停止后继续收流的截止时间 */
        @Volatile internal var drainUntil = 0L

        internal var job: Job = initialJob
    }

    /** 停止当前朗读（发送、停止生成、切换会话、关闭通话等场景调用） */
    fun stop() {
        val session = current ?: return
        session.playback = false
        session.drainUntil = System.currentTimeMillis() + DRAIN_LIMIT_MS
        current = null
        session.player.stop()
        _state.value = ReadAloudState()
    }

    /** ViewModel 销毁：停止并取消后台收尾。 */
    fun release() {
        stop()
        scope.cancel()
    }

    /**
     * 开始朗读一条回复的正文；会先停掉正在朗读的内容。
     * onFirstAudio 在首帧音频开始播放时回调（用于状态切换 loading → playing）。
     */
    fun start(
        apiKey: String,
        messageId: String,
        text: String,
        onError: (String) -> Unit,
    ) {
        stop()
        val player = PcmPlayer()
        val session = Session(player, Job())
        current = session
        _state.value = ReadAloudState(messageId = messageId, playing = false)
        val key = cache.key(text, voice)
        session.job = scope.launch {
            try {
                val cached = cache.readyFile(key)
                if (cached != null) {
                    playCached(cached, session, player)
                } else {
                    synthesize(apiKey, text, key, session, player)
                }
            } catch (error: CancellationException) {
                // stop()/release() 打断，无需提示
            } catch (error: Throwable) {
                if (current === session && session.playback) {
                    current = null
                    _state.value = ReadAloudState()
                    onError(describeError(error))
                }
            }
        }
    }

    /** 同一条正在朗读时调用等于停止 */
    fun toggle(apiKey: String, messageId: String, text: String, onError: (String) -> Unit) {
        if (_state.value.messageId == messageId) {
            stop()
            return
        }
        start(apiKey, messageId, text, onError)
    }

    private fun playCached(file: File, session: Session, player: PcmPlayer) {
        FileInputStream(file).use { input ->
            // 跳过 WAV 头
            var skipped = 0L
            while (skipped < TtsCache.WAV_HEADER_SIZE) {
                val step = input.skip(TtsCache.WAV_HEADER_SIZE - skipped)
                if (step <= 0) break
                skipped += step
            }
            val buffer = ByteArray(TTS_CHUNK)
            var firstAudio = false
            while (session.playback) {
                val read = input.read(buffer)
                if (read == -1) break
                if (read > 0) {
                    player.push(if (read == buffer.size) buffer else buffer.copyOf(read))
                    if (!firstAudio) {
                        firstAudio = true
                        if (current === session) {
                            _state.value = ReadAloudState(_state.value.messageId, playing = true)
                        }
                    }
                }
            }
        }
        if (session.playback) finishPlayer(session, player)
    }

    private suspend fun synthesize(
        apiKey: String,
        text: String,
        key: String,
        session: Session,
        player: PcmPlayer,
    ) {
        // 用户在请求发出前就停止了：不发起计费请求
        if (!session.playback) return
        val stream = client.synthesizeStream(apiKey, text, voice)
        val part = cache.tempFile(key)
        var out: FileOutputStream? = null
        var completed = false
        try {
            out = FileOutputStream(part)
            // 占位 WAV 头；收到 EOF 后再回填空位
            out.write(ByteArray(TtsCache.WAV_HEADER_SIZE))
            val buffer = ByteArray(TTS_CHUNK)
            var total = 0L
            var firstAudio = false
            while (true) {
                if (!session.playback) {
                    val expired = session.drainUntil in 1..System.currentTimeMillis()
                    if (expired || total >= DRAIN_LIMIT_BYTES) break
                }
                val read = stream.read(buffer)
                if (read == -1) {
                    completed = true
                    break
                }
                if (read <= 0) continue
                out.write(buffer, 0, read)
                total += read
                if (session.playback) {
                    player.push(if (read == buffer.size) buffer else buffer.copyOf(read))
                    if (!firstAudio) {
                        firstAudio = true
                        if (current === session) {
                            _state.value = ReadAloudState(_state.value.messageId, playing = true)
                        }
                    }
                }
            }
            out.close()
            out = null
            if (completed) {
                cache.finalize(key, part)
            } else {
                part.delete()
            }
            if (completed && session.playback) finishPlayer(session, player)
        } catch (error: Throwable) {
            runCatching { out?.close() }
            part.delete()
            throw error
        } finally {
            runCatching { out?.close() }
            runCatching { stream.close() }
        }
    }

    private fun finishPlayer(session: Session, player: PcmPlayer) {
        // 播完（AudioTrack 排空）才回 idle：声波停、顶键复原
        player.onPlaybackEnded = {
            if (current === session && session.playback) {
                current = null
                _state.value = ReadAloudState()
            }
        }
        player.finish()
    }

    companion object {
        /** 流式读取块大小（64ms @ 24kHz 16-bit） */
        private const val TTS_CHUNK = 3072

        /** 停止后继续收流的上限：60 秒 / 64 MiB */
        private const val DRAIN_LIMIT_MS = 60_000L
        private const val DRAIN_LIMIT_BYTES = 64L * 1024 * 1024

        /**
         * 朗读失败在界面上显示的文案（对齐 Web describeReadAloudError）。
         * 400 表示这段正文服务端无法合成，与其余失败区分开。
         */
        fun describeError(error: Throwable): String = when {
            error is ApiException && error.status == 400 -> tr("这条回答暂时无法朗读")
            error is ApiException && error.status == 401 -> tr("API Key 无效，请检查后重试")
            error is ApiException && error.message?.contains("Insufficient Balance", true) == true ->
                tr("账户余额不足，请充值后重试")
            error is ApiException && error.status == 429 -> tr("请求过于频繁，请稍后再试")
            else -> tr("朗读失败，请稍后再试")
        }
    }
}
