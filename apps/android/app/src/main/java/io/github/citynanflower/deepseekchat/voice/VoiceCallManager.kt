package io.github.citynanflower.deepseekchat.voice

import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.VoiceTurnOverrides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 语音通话阶段（对齐 Web voice/callStore.ts 的 VoiceCallPhase） */
enum class VoiceCallPhase { Idle, Listening, Transcribing, Thinking, Speaking }

data class VoiceCallState(
    val open: Boolean = false,
    val phase: VoiceCallPhase = VoiceCallPhase.Idle,
    /** 麦克风开关（关闭时释放音轨） */
    val micEnabled: Boolean = false,
    /** 本次通话所在会话；欢迎页发起时为 null，首轮自动建会话 */
    val sessionId: String? = null,
    /** 通话开始时会话已有消息数，用于文字模式只显示通话内容 */
    val startIndex: Int = 0,
    val userText: String = "",
    val assistantText: String = "",
    /** 文字转录模式：页面以文字为主，语音球退到背景 */
    val textMode: Boolean = false,
    val voice: String = "stella",
    val searchEnabled: Boolean = false,
    val scenario: VoiceScenario = VoiceScenario.DEFAULT,
    /** 实时音量 0–1，驱动球体流体 */
    val level: Float = 0f,
)

/**
 * 实时语音通话（连续聆听 + ASR + 流式回答 + 流式朗读，对齐 Web voice/callStore.ts）：
 * - 连续聆听：麦克风保持开启，VAD 在每段话结束后产出 WAV → 整段 ASR → 流式回答；
 * - 打断：回答播放/思考期间用户开口，立即停播并停止生成，继续收音；
 * - 默认关闭深度思考（降低首字延迟）；智能搜索按需开启（仅极速模式）；
 * - 情景（面试/辩论/同传/英语陪练）通过 system 尾注只影响本轮，不写入会话快照。
 */
class VoiceCallManager(private val vm: ChatViewModel) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(VoiceCallState())
    val state: StateFlow<VoiceCallState> = _state.asStateFlow()

    private var recorder: ContinuousRecorder? = null
    private var speaker: CallSpeaker? = null
    private var followJob: Job? = null
    private var pending = ArrayDeque<ByteArray>()
    private var processing = false
    private var assistantActive = false
    private var trackedSessionId: String? = null
    private var ttsErrorShown = false
    private var operation = 0

    private val haptics: (HapticPattern) -> Unit = { pattern ->
        DsHaptics.perform(vm.appContext, pattern, vm.state.value.settings.haptics)
    }

    /** 朗读播放音量包络（CallSpeaker 回调写入），回答期间驱动球体缩放 */
    private var speakLevel = 0f
    private var speakLevelAt = 0L

    /** 正常说话阈值（与 ContinuousRecorder 默认一致） */
    private val speechThreshold = ContinuousRecorder.SPEECH_RMS
    /** 回答播放期间提高阈值，降低扬声器回声误触发 */
    private val speakingThreshold = ContinuousRecorder.SPEAKING_RMS

    private fun patch(partial: (VoiceCallState) -> VoiceCallState) {
        _state.value = partial(_state.value)
    }

    private fun phaseForMic(): VoiceCallPhase = when {
        assistantActive -> _state.value.phase
        _state.value.micEnabled -> VoiceCallPhase.Listening
        else -> VoiceCallPhase.Idle
    }

    // ---------------------------------------------------------------------
    // 开关通话
    // ---------------------------------------------------------------------

    /** 打开通话；返回 false 表示被入口校验拦下（无 Key / 正在生成 / 正在导入） */
    fun open(): Boolean {
        if (_state.value.open) return true
        if (!vm.state.value.hasApiKey) {
            vm.notify(tr("请先在设置中填写 API Key"))
            return false
        }
        if (vm.state.value.importing) return false
        if (vm.state.value.streaming) {
            vm.notify(tr("当前正在生成回复，请稍候再试"))
            return false
        }
        vm.stopReadAloud()
        val chat = vm.state.value
        val startIndex = chat.active?.visibleMessages()?.size ?: 0
        trackedSessionId = chat.active?.id
        pending.clear()
        processing = false
        assistantActive = false
        ttsErrorShown = false
        patch {
            it.copy(
                open = true,
                phase = VoiceCallPhase.Idle,
                micEnabled = false,
                sessionId = chat.active?.id,
                startIndex = startIndex,
                userText = "",
                assistantText = "",
                textMode = false,
                voice = chat.settings.ttsVoice,
                searchEnabled = false,
                scenario = VoiceScenario.DEFAULT,
                level = 0f,
            )
        }
        haptics(HapticPattern.CallStart)
        startRecorder()
        return true
    }

    fun close() {
        if (!_state.value.open) return
        operation += 1
        recorder?.stop()
        recorder = null
        releaseAssistant()
        pending.clear()
        trackedSessionId?.let { if (vm.state.value.streaming) vm.stop() }
        patch {
            it.copy(
                open = false,
                phase = VoiceCallPhase.Idle,
                micEnabled = false,
                sessionId = null,
                startIndex = 0,
                userText = "",
                assistantText = "",
                textMode = false,
                level = 0f,
            )
        }
        haptics(HapticPattern.CallEnd)
    }

    /** 打断当前回答：停播 + 停止生成，麦克风保持监听 */
    private fun interruptAssistant() {
        if (!assistantActive) return
        haptics(HapticPattern.Warning)
        releaseAssistant()
        if (vm.state.value.streaming) vm.stop()
        patch { it.copy(phase = phaseForMic()) }
    }

    private fun releaseAssistant() {
        followJob?.cancel()
        followJob = null
        speaker?.stop()
        speaker = null
        assistantActive = false
        speakLevel = 0f
        setThreshold(false)
    }

    private fun setThreshold(speaking: Boolean) {
        recorder?.setThreshold(if (speaking) speakingThreshold else speechThreshold)
    }

    // ---------------------------------------------------------------------
    // 录音 / VAD
    // ---------------------------------------------------------------------

    private fun startRecorder() {
        val recorder = ContinuousRecorder(
            onUtterance = { audio ->
                if (_state.value.open) {
                    synchronized(pending) { pending.add(audio) }
                    scope.launch { processQueue() }
                }
            },
            onSpeechStart = {
                if (_state.value.open && assistantActive) {
                    interruptAssistant()
                }
            },
            onLevel = { level ->
                // 回答播放期间改用朗读包络（麦克风此时近静音），避免球体不动
                if (_state.value.open && !assistantActive) {
                    patch { it.copy(level = (level / 0.15f).coerceAtMost(1f)) }
                }
            },
            onError = { handleRecorderError() },
        )
        this.recorder = recorder
        scope.launch {
            val enabled = withContext(Dispatchers.IO) { recorder.setEnabled(true) }
            if (recorder !== this@VoiceCallManager.recorder) {
                recorder.stop()
                return@launch
            }
            patch {
                it.copy(
                    micEnabled = enabled,
                    // 注意：phaseForMic() 读的是 _state.value（旧值），此时 micEnabled 尚未写回，
                    // 直接调用会把 phase 算错（Listening 文案 + 静音图标）。这里显式推导。
                    phase = when {
                        !enabled -> VoiceCallPhase.Idle
                        assistantActive -> it.phase
                        else -> VoiceCallPhase.Listening
                    },
                )
            }
        }
    }

    private fun handleRecorderError() {
        patch {
            it.copy(micEnabled = false, phase = VoiceCallPhase.Idle)
        }
        vm.notify(tr("麦克风启动失败，请检查权限或设备"))
    }

    /** 麦克风开关：UI 立即切换，音频开关在 IO 线程完成；失败时回滚真实状态 */
    fun toggleMic() {
        val recorder = recorder ?: return
        haptics(HapticPattern.Select)
        val target = !_state.value.micEnabled
        // 先反馈，不等 AudioRecord 启停
        patch {
            it.copy(
                micEnabled = target,
                phase = when {
                    !target -> if (assistantActive) it.phase else VoiceCallPhase.Idle
                    assistantActive -> it.phase
                    else -> VoiceCallPhase.Listening
                },
                level = if (target) it.level else 0f,
            )
        }
        scope.launch {
            val enabled = withContext(Dispatchers.IO) { recorder.setEnabled(target) }
            if (enabled != target) {
                // 启停失败：以真实状态回滚 UI
                patch {
                    it.copy(
                        micEnabled = enabled,
                        phase = when {
                            !enabled -> VoiceCallPhase.Idle
                            assistantActive -> it.phase
                            else -> VoiceCallPhase.Listening
                        },
                    )
                }
            } else if (enabled) {
                setThreshold(assistantActive)
            }
        }
    }

    // ---------------------------------------------------------------------
    // 转写 → 回答
    // ---------------------------------------------------------------------

    private suspend fun processQueue() {
        if (processing || !_state.value.open) return
        processing = true
        try {
            while (true) {
                val audio = synchronized(pending) { pending.removeFirstOrNull() } ?: break
                if (!_state.value.open) break
                // 用户在上一条回答期间又说了话：先打断，再处理新片段
                if (assistantActive) interruptAssistant()
                operation += 1
                val currentOperation = operation
                patch { it.copy(phase = VoiceCallPhase.Transcribing) }
                try {
                    val apiKey = vm.apiKey() ?: run {
                        patch { it.copy(phase = phaseForMic()) }
                        vm.notify(tr("请先在设置中填写 API Key"))
                        return
                    }
                    val text = withContext(Dispatchers.IO) {
                        vm.transcribeAudio(apiKey, audio)
                    }
                    if (!_state.value.open || operation != currentOperation) continue
                    if (text.isBlank()) {
                        patch { it.copy(phase = phaseForMic()) }
                        vm.notify(tr("未识别到语音内容"))
                        haptics(HapticPattern.Warning)
                        continue
                    }
                    haptics(HapticPattern.Success)
                    patch { it.copy(userText = text.trim(), phase = VoiceCallPhase.Thinking) }
                    sendTurn(text.trim())
                } catch (error: Throwable) {
                    if (_state.value.open && operation == currentOperation) {
                        patch { it.copy(phase = phaseForMic()) }
                        haptics(HapticPattern.Error)
                        vm.notify(tr("语音识别失败，请稍后再试"))
                    }
                }
            }
        } finally {
            processing = false
        }
    }

    /** 提交一轮转写文本，并开始播放回答 */
    private suspend fun sendTurn(text: String): Boolean {
        patch { it.copy(phase = VoiceCallPhase.Thinking) }
        val overrides = VoiceTurnOverrides(
            thinking = false,
            search = _state.value.searchEnabled,
            systemSuffix = _state.value.scenario.prompt.takeIf { it.isNotEmpty() },
        )
        var sessionId = vm.sendVoiceTurn(text, overrides)
        if (sessionId == null) {
            // 会话可能还在收尾上一轮：等待被停止的流落盘（最多 2 秒）后重试
            waitStreamEnd()
            if (!_state.value.open) return false
            sessionId = vm.sendVoiceTurn(text, overrides)
        }
        if (sessionId == null) {
            patch { it.copy(phase = phaseForMic()) }
            vm.notify(tr("回答生成失败，请重试"))
            return false
        }
        trackedSessionId = sessionId
        ttsErrorShown = false
        assistantActive = true
        setThreshold(true)
        patch { it.copy(sessionId = sessionId, phase = VoiceCallPhase.Thinking) }
        val apiKey = vm.apiKey() ?: ""
        val completion = kotlinx.coroutines.CompletableDeferred<Unit>()
        val speaker = CallSpeaker(
            apiKey = apiKey,
            voice = _state.value.voice,
            onStart = {
                if (_state.value.open && assistantActive) {
                    patch { it.copy(phase = VoiceCallPhase.Speaking) }
                    haptics(HapticPattern.Receive)
                }
            },
            onError = {
                if (!ttsErrorShown) {
                    ttsErrorShown = true
                    vm.notify(tr("语音合成失败，请稍后再试"))
                }
            },
            onEnded = { completion.complete(Unit) },
            onLevel = { rms ->
                speakLevel = (rms / 0.15f).coerceAtMost(1f)
                speakLevelAt = System.currentTimeMillis()
            },
        )
        this.speaker = speaker
        followReply(speaker, sessionId, completion)
        return true
    }

    /** 等待被停止的上一轮流收尾（最多 2 秒），避免紧接的语音轮被误判为「生成中」 */
    private suspend fun waitStreamEnd() {
        withTimeoutOrNull(2000) {
            while (vm.state.value.streaming) {
                delay(50)
            }
        }
    }

    /** 监听本轮回答：文本增量交给 speaker，结束后等播放完毕回到聆听 */
    private fun followReply(speaker: CallSpeaker, sessionId: String, completion: kotlinx.coroutines.CompletableDeferred<Unit>) {
        followJob?.cancel()
        followJob = scope.launch {
            var replyDone = false
            var lastPushedText = ""
            while (_state.value.open && assistantActive && !replyDone) {
                val snapshot = vm.state.value
                val active = snapshot.active
                if (active != null && active.id == sessionId) {
                    val last = active.visibleMessages()
                        .lastOrNull { it.role == "assistant" }
                    if (last != null) {
                        val text = getReplyText(last.blocks)
                        if (text.isNotBlank() && text != lastPushedText) {
                            lastPushedText = text
                            patch { it.copy(assistantText = text) }
                            speaker.pushText(text)
                        }
                    }
                    val streaming = last?.status == "streaming" ||
                        (snapshot.streaming && snapshot.active?.id == sessionId)
                    if (!streaming) {
                        replyDone = true
                        if (last?.status == "error") {
                            releaseAssistant()
                            patch { it.copy(phase = phaseForMic()) }
                            vm.notify(tr("回答生成失败，请重试"))
                            haptics(HapticPattern.Error)
                            break
                        }
                        // 朗读剩余文本；打断（barge-in）会取消本协程，状态由 interruptAssistant 处理
                        speaker.finish()
                        completion.await()
                        if (!_state.value.open) break
                        releaseAssistant()
                        patch { it.copy(phase = phaseForMic()) }
                        break
                    }
                }
                // 朗读包络 → 球体缩放；句间空隙（>150ms 无新块）平滑回落
                if (assistantActive) {
                    val fresh = System.currentTimeMillis() - speakLevelAt < 150
                    patch { it.copy(level = if (fresh) speakLevel else it.level * 0.8f) }
                }
                delay(60)
            }
        }
    }

    // ---------------------------------------------------------------------
    // 通话设置
    // ---------------------------------------------------------------------

    fun setVoice(voice: String) {
        haptics(HapticPattern.Select)
        patch { it.copy(voice = voice) }
        // 与全局朗读音色保持一致，下次通话继续使用
        vm.setTtsVoice(voice)
    }

    fun setSearch(enabled: Boolean) {
        haptics(HapticPattern.Tap)
        patch { it.copy(searchEnabled = enabled) }
    }

    fun setScenario(scenario: VoiceScenario) {
        haptics(HapticPattern.Select)
        patch { it.copy(scenario = scenario) }
    }

    /** 文字模式：页面以转录为主，语音球退到背景 */
    fun toggleTextMode() {
        haptics(HapticPattern.Tap)
        patch { it.copy(textMode = !_state.value.textMode) }
    }

    fun release() {
        close()
        scope.cancel()
    }
}
