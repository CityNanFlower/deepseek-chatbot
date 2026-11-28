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

/**
 * 朗读：同一时间只读一条回复（对齐 Web services/speech/readAloud.ts）。
 * 请求 TTS 的裸 PCM 流，边收边用 AudioTrack 播放，首帧到达即出声。
 * 状态：loading（已请求、未出声）→ playing → 结束回到 idle。
 */
data class ReadAloudState(
    /** 正在朗读的回复 id */
    val messageId: String? = null,
    val playing: Boolean = false,
)

class ReadAloudManager(private val client: DeepSeekClient) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(ReadAloudState())
    val state: StateFlow<ReadAloudState> = _state.asStateFlow()

    private var current: Session? = null
    private var voice: String = "stella"

    fun updateVoice(value: String) {
        voice = value
    }

    class Session internal constructor(
        val player: PcmPlayer,
        initialJob: Job,
    ) {
        @Volatile internal var cancelled = false
        internal var job: Job = initialJob
    }

    /** 停止当前朗读（发送、停止生成、切换会话、关闭通话等场景调用） */
    fun stop() {
        val session = current ?: return
        session.cancelled = true
        current = null
        session.player.stop()
        session.job.cancel()
        _state.value = ReadAloudState()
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
        session.job = scope.launch {
            try {
                val stream = client.synthesizeStream(apiKey, text, voice)
                try {
                    val buffer = ByteArray(TTS_CHUNK)
                    var firstAudio = false
                    while (!session.cancelled) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        if (read > 0) {
                            player.push(if (read == buffer.size) buffer else buffer.copyOf(read))
                            if (!firstAudio) {
                                firstAudio = true
                                if (current === session) {
                                    _state.value = ReadAloudState(messageId, playing = true)
                                }
                            }
                        }
                    }
                } finally {
                    stream.close()
                }
                if (session.cancelled) return@launch
                // 播完（AudioTrack 排空）才回 idle：声波停、顶键复原
                player.onPlaybackEnded = {
                    if (current === session && !session.cancelled) {
                        current = null
                        _state.value = ReadAloudState()
                    }
                }
                player.finish()
            } catch (error: CancellationException) {
                // stop() 打断，无需提示
            } catch (error: Throwable) {
                if (current === session && !session.cancelled) {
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

    companion object {
        /** 流式读取块大小（64ms @ 24kHz 16-bit） */
        private const val TTS_CHUNK = 3072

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
