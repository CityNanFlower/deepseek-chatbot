package io.github.citynanflower.deepseekchat.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.citynanflower.deepseekchat.api.AccountBalance
import io.github.citynanflower.deepseekchat.api.ApiException
import io.github.citynanflower.deepseekchat.api.BalanceInfo
import io.github.citynanflower.deepseekchat.api.ChatModel
import io.github.citynanflower.deepseekchat.api.DeepSeekClient
import io.github.citynanflower.deepseekchat.api.MessageUsage
import io.github.citynanflower.deepseekchat.api.StreamEvent
import io.github.citynanflower.deepseekchat.api.buildMessageRequest
import io.github.citynanflower.deepseekchat.api.textDelta
import io.github.citynanflower.deepseekchat.api.thinkingDelta
import io.github.citynanflower.deepseekchat.api.title
import io.github.citynanflower.deepseekchat.archive.PortableArchive
import io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.ModeProfile
import io.github.citynanflower.deepseekchat.chat.ReplyAccumulator
import io.github.citynanflower.deepseekchat.chat.TITLE_SYSTEM_PROMPT
import io.github.citynanflower.deepseekchat.chat.ThinkingMode
import io.github.citynanflower.deepseekchat.chat.ToolMode
import io.github.citynanflower.deepseekchat.chat.buildSystemPrompt
import io.github.citynanflower.deepseekchat.chat.getContextRounds
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.chat.thinkingEnabled
import io.github.citynanflower.deepseekchat.chat.toLocalUsage
import io.github.citynanflower.deepseekchat.chat.toRequestMessages
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.SUMMARY_MAX_TOKENS
import io.github.citynanflower.deepseekchat.context.SUMMARY_SYSTEM
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.context.buildSummaryPrompt
import io.github.citynanflower.deepseekchat.data.AttachmentStore
import io.github.citynanflower.deepseekchat.data.SessionRepository
import io.github.citynanflower.deepseekchat.data.SettingsStore
import io.github.citynanflower.deepseekchat.local.LocalError
import io.github.citynanflower.deepseekchat.local.LocalFile
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.LocalUsage
import io.github.citynanflower.deepseekchat.local.bool
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.withCurrent
import io.github.citynanflower.deepseekchat.local.toPortable
import io.github.citynanflower.deepseekchat.local.visibleMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

data class SessionSummary(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val pinned: Boolean,
    val messageCount: Int,
)

data class DraftAttachment(
    val file: LocalFile,
    val uploading: Boolean = false,
    val error: String? = null,
)

data class SettingsState(
    val hasApiKey: Boolean = false,
    val locale: String = "system",
    val theme: String = "system",
    val ttsVoice: String = "stella",
    val autoReadAloud: Boolean = false,
    val thinking: Boolean = false,
    val search: Boolean = false,
    val userName: String = "",
    val avatarPath: String? = null,
    val thinkingAutoCollapse: Boolean = false,
    val fontSizeScale: Float = SettingsStore.STANDARD_FONT_SCALE,
    val fontSizeFollowSystem: Boolean = true,
    val defaultMode: String = "chat",
    val createModelTier: String = "flash",
    val showModeSelector: Boolean = true,
    val haptics: Boolean = true,
    val contextBudget: String = "daily",
    val contextManagerEnabled: Boolean = false,
    val autoMemory: Boolean = false,
    val location: String? = null,
)

data class BalanceState(
    val loading: Boolean = false,
    val available: Boolean? = null,
    val balances: List<BalanceInfo> = emptyList(),
    val error: String? = null,
)

data class ChatUiState(
    val sessions: List<SessionSummary> = emptyList(),
    val active: LocalSession? = null,
    val input: String = "",
    val attachments: List<DraftAttachment> = emptyList(),
    val streaming: Boolean = false,
    val settings: SettingsState = SettingsState(),
    val welcomeMode: ModeId = ModeId.Chat,
    val welcomeCreateTier: CreateTier = CreateTier.Flash,
    val welcomePreset: LocalPreset? = null,
    val welcomeGenreId: String = "free",
    val welcomeTemperature: Double = 1.0,
    val presets: List<LocalPreset> = emptyList(),
    val importing: Boolean = false,
    val notice: String? = null,
    val balance: BalanceState = BalanceState(),
) {
    val hasApiKey: Boolean get() = settings.hasApiKey
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = SettingsStore(application)
    private val repository = SessionRepository(application)
    private val attachments = AttachmentStore(application)
    private val client = DeepSeekClient()

    private val _state = MutableStateFlow(
        ChatUiState(
            sessions = summaries(),
            settings = snapshotSettings(),
            presets = settings.presets(),
            welcomeMode = initialWelcomeMode(),
            welcomeCreateTier = createTier(settings.createModelTier),
        )
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var streamJob: Job? = null
    private var streamSessionId: String? = null
    private var streamMessageId: String? = null
    /** 草稿按目标保存："" = 欢迎页；会话 id = 会话内。 */
    private val drafts = HashMap<String, Pair<String, List<DraftAttachment>>>()

    init {
        // 首次进入若有历史，恢复上次停留的欢迎模式。
        settings.lastWelcomeMode.takeIf { it.isNotBlank() }?.let { last ->
            val mode = ModeId.from(last)
            if (_state.value.settings.showModeSelector) {
                _state.value = _state.value.copy(welcomeMode = mode)
            }
        }
    }

    // -----------------------------------------------------------------------
    // 导航 / 会话
    // -----------------------------------------------------------------------

    fun newChat() {
        if (_state.value.streaming) stop()
        stashDraft()
        _state.value = _state.value.copy(
            active = null,
            input = "",
            attachments = emptyList(),
            notice = null,
        )
        restoreDraft("")
    }

    fun openSession(id: String) {
        if (_state.value.active?.id == id) return
        if (_state.value.streaming) stop()
        stashDraft()
        val session = repository.load(id) ?: return
        _state.value = _state.value.copy(active = session, notice = null)
        restoreDraft(id)
    }

    fun closeSession() {
        if (_state.value.streaming) stop()
        stashDraft()
        _state.value = _state.value.copy(active = null, input = "", attachments = emptyList())
        restoreDraft("")
    }

    fun deleteSession(id: String) {
        if (streamSessionId == id) stop()
        val session = repository.load(id)
        session?.messages?.forEach { message -> message.files.forEach(attachments::delete) }
        repository.delete(id)
        drafts.remove(id)
        _state.value = _state.value.copy(
            sessions = summaries(),
            active = if (_state.value.active?.id == id) null else _state.value.active,
        )
    }

    fun renameSession(id: String, title: String) {
        if (title.isBlank()) return
        repository.rename(id, title)
        _state.value = _state.value.copy(
            sessions = summaries(),
            active = if (_state.value.active?.id == id) repository.load(id) else _state.value.active,
        )
    }

    fun togglePinned(id: String) {
        val session = repository.load(id) ?: return
        repository.setPinned(id, !session.pinned)
        _state.value = _state.value.copy(
            sessions = summaries(),
            active = if (_state.value.active?.id == id) repository.load(id) else _state.value.active,
        )
    }

    fun deleteAllSessions() {
        stop()
        repository.deleteAll()
        attachments.clear()
        drafts.clear()
        _state.value = _state.value.copy(
            sessions = emptyList(),
            active = null,
            input = "",
            attachments = emptyList(),
        )
    }

    // -----------------------------------------------------------------------
    // 输入 / 草稿 / 附件
    // -----------------------------------------------------------------------

    fun setInput(value: String) {
        val key = draftKey()
        val current = drafts[key] ?: ("" to emptyList())
        drafts[key] = value to current.second
        _state.value = _state.value.copy(input = value)
    }

    fun addAttachment(uri: Uri) {
        val file = attachments.import(uri) ?: run {
            notify("无法读取该文件")
            return
        }
        val maxFiles = 20
        if (_state.value.attachments.size >= maxFiles) {
            attachments.delete(file)
            notify("上传文件最多支持 $maxFiles 个")
            return
        }
        val profile = activeProfile()
        if (file.isImage && !modelSupportsVision(profile.model)) {
            attachments.delete(file)
            notify("当前模式不支持图片附件，已取消添加")
            return
        }
        val next = _state.value.attachments + DraftAttachment(file)
        val key = draftKey()
        drafts[key] = _state.value.input to next
        _state.value = _state.value.copy(attachments = next)
    }

    fun removeAttachment(id: String) {
        val file = _state.value.attachments.firstOrNull { it.file.id == id }?.file
        file?.let(attachments::delete)
        val next = _state.value.attachments.filterNot { it.file.id == id }
        drafts[draftKey()] = _state.value.input to next
        _state.value = _state.value.copy(attachments = next)
    }

    fun retryAttachment(id: String) {
        val item = _state.value.attachments.firstOrNull { it.file.id == id } ?: return
        val next = _state.value.attachments.map {
            if (it.file.id == id) it.copy(error = null) else it
        }
        drafts[draftKey()] = _state.value.input to next
        _state.value = _state.value.copy(attachments = next)
    }

    private fun draftKey(): String = _state.value.active?.id ?: ""

    private fun stashDraft() {
        val key = draftKey()
        drafts[key] = _state.value.input to _state.value.attachments
    }

    private fun restoreDraft(key: String) {
        val draft = drafts[key] ?: ("" to emptyList())
        _state.value = _state.value.copy(input = draft.first, attachments = draft.second)
    }

    // -----------------------------------------------------------------------
    // 欢迎页模式 / 预设 / 体裁 / 温度
    // -----------------------------------------------------------------------

    fun setWelcomeMode(mode: ModeId) {
        if (_state.value.active != null) return
        settings.lastWelcomeMode = mode.wire
        _state.value = _state.value.copy(welcomeMode = mode)
    }

    fun setWelcomeCreateTier(tier: CreateTier) {
        if (_state.value.active != null) return
        settings.createModelTier = tier.wire
        _state.value = _state.value.copy(welcomeCreateTier = tier)
    }

    fun setWelcomePreset(preset: LocalPreset?) {
        if (_state.value.active != null) return
        _state.value = _state.value.copy(welcomePreset = preset)
    }

    fun setWelcomeGenre(id: String) {
        if (_state.value.active != null) return
        _state.value = _state.value.copy(welcomeGenreId = id)
    }

    fun setWelcomeTemperature(value: Double) {
        if (_state.value.active != null) return
        _state.value = _state.value.copy(welcomeTemperature = value.coerceIn(0.85, 1.0))
    }

    fun setSessionCreateTier(tier: CreateTier) {
        val active = _state.value.active ?: return
        if (active.modeId != "create" || _state.value.streaming) return
        val updated = active.copy(createModel = if (tier == CreateTier.Pro) ChatModel.Pro.wire else ChatModel.Flash.wire)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated, sessions = summaries())
    }

    fun setSessionPreset(preset: LocalPreset?) {
        val active = _state.value.active ?: return
        if (active.modeId != "create" || _state.value.streaming) return
        val updated = active.copy(preset = preset)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
    }

    fun setSessionGenre(id: String) {
        val active = _state.value.active ?: return
        if (active.modeId != "create" || _state.value.streaming) return
        val updated = active.copy(genreId = id)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
    }

    fun setSessionTemperature(value: Double) {
        val active = _state.value.active ?: return
        if (active.modeId != "create" || _state.value.streaming) return
        val updated = active.copy(temperature = value.coerceIn(0.85, 1.0))
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
    }

    // -----------------------------------------------------------------------
    // 发送 / 停止 / 重试 / 续写 / 分支
    // -----------------------------------------------------------------------

    fun send() {
        val current = _state.value
        if (current.streaming || current.importing) return
        val text = current.input.trim()
        val files = current.attachments
        if (text.isEmpty() && files.isEmpty()) return
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            notify("请先在设置中填写 API Key")
            return
        }
        val active = current.active
        val session = active ?: createSessionFromWelcome()
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val thinking = profile.thinkingEnabled(current.settings.thinking)
        val search = current.settings.search && profile.tools == ToolMode.UrlAndSearch
        val now = System.currentTimeMillis()
        val parentId = session.visibleMessages().lastOrNull()?.id
        val user = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = parentId,
            role = "user",
            createdAt = now,
            content = text,
            files = files.map { it.file },
        )
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = now,
            model = profile.model.wire,
            thinking = thinking,
            search = search,
            prefix = true,
            status = "streaming",
            blocks = emptyList(),
        )
        var messages = session.messages.map { message ->
            if (message.id == parentId) message.copy(selectedChildId = user.id) else message
        }
        messages = messages + user + assistant
        val title = session.title.takeIf { it.isNotBlank() } ?: text.replace('\n', ' ').take(24)
        var updated = session.copy(
            title = title,
            updatedAt = now,
            messages = messages,
            rootMessageId = session.rootMessageId ?: user.id,
        ).withCurrent(assistant.id)
        repository.save(updated)
        drafts[draftKey()] = "" to emptyList()
        _state.value = _state.value.copy(
            active = updated,
            input = "",
            attachments = emptyList(),
            streaming = true,
            sessions = summaries(),
            notice = null,
        )
        streamSessionId = updated.id
        streamMessageId = assistant.id
        beginStream(updated, user, assistant, apiKey, systemPrompt = buildSystemPrompt(updated))
    }

    fun stop() {
        val job = streamJob
        streamJob = null
        job?.cancel()
    }

    fun regenerate(messageId: String) {
        val current = _state.value
        if (current.streaming) return
        val session = current.active ?: return
        val message = session.messages.firstOrNull { it.id == messageId } ?: return
        if (message.role != "assistant") return
        val user = message.parentId?.let { parentId -> session.messages.firstOrNull { it.id == parentId } }
            ?: return
        val apiKey = settings.apiKey() ?: run { notify("请先在设置中填写 API Key"); return }
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val thinking = message.thinking || profile.thinkingEnabled(current.settings.thinking)
        val search = message.search
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = System.currentTimeMillis(),
            model = profile.model.wire,
            thinking = thinking,
            search = search,
            prefix = true,
            status = "streaming",
        )
        val messages = session.messages.map {
            if (it.id == user.id) it.copy(selectedChildId = assistant.id) else it
        } + assistant
        val updated = session.copy(messages = messages, updatedAt = System.currentTimeMillis())
            .withCurrent(assistant.id)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated, streaming = true, sessions = summaries())
        streamSessionId = updated.id
        streamMessageId = assistant.id
        beginStream(updated, user, assistant, apiKey, systemPrompt = buildSystemPrompt(updated))
    }

    fun continueReply(messageId: String) {
        val current = _state.value
        if (current.streaming) return
        val session = current.active ?: return
        val prefix = session.messages.firstOrNull { it.id == messageId } ?: return
        if (prefix.role != "assistant") return
        val user = prefix.parentId?.let { id -> session.messages.firstOrNull { it.id == id } } ?: return
        val apiKey = settings.apiKey() ?: run { notify("请先在设置中填写 API Key"); return }
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = System.currentTimeMillis(),
            model = profile.model.wire,
            thinking = prefix.thinking,
            search = prefix.search,
            prefix = true,
            status = "streaming",
        )
        val messages = session.messages.map {
            if (it.id == user.id) it.copy(selectedChildId = assistant.id) else it
        } + assistant
        val updated = session.copy(messages = messages, updatedAt = System.currentTimeMillis())
            .withCurrent(assistant.id)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated, streaming = true, sessions = summaries())
        streamSessionId = updated.id
        streamMessageId = assistant.id
        beginStream(
            updated,
            user,
            assistant,
            apiKey,
            systemPrompt = buildSystemPrompt(updated),
            prefix = prefix,
        )
    }

    fun switchVersion(messageId: String) {
        if (_state.value.streaming) return
        val session = _state.value.active ?: return
        val updated = session.withCurrent(messageId)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
    }

    private fun beginStream(
        session: LocalSession,
        question: LocalMessage,
        assistant: LocalMessage,
        apiKey: String,
        systemPrompt: String,
        prefix: LocalMessage? = null,
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val profile = resolveSessionProfile(session.modeId, session.createModel)
            val history = session.visibleMessages()
                .takeWhile { it.id != question.id }
            val contextBudget = ContextBudgetId.from(_state.value.settings.contextBudget)
            val contextEnabled = _state.value.settings.contextManagerEnabled
            val rounds = if (contextEnabled) {
                analyzeSessionContext(session, contextBudget, true).plan.rounds
            } else {
                getContextRounds(history)
            }
            val messages = toRequestMessages(
                history = history,
                question = question,
                prefix = prefix,
                thinking = assistant.thinking,
                includeImages = modelSupportsVision(profile.model),
                rounds = rounds,
            )
            val tools = when (profile.tools) {
                ToolMode.UrlAndSearch -> buildList {
                    add("deepseek_read_url")
                    if (assistant.search) add("deepseek_web_search")
                }
                ToolMode.Url -> listOf("deepseek_read_url")
                ToolMode.None -> emptyList()
            }
            val isFirstRound = history.none { it.role == "assistant" }
            val request = buildMessageRequest(
                model = profile.model,
                system = systemPrompt,
                messages = messages,
                thinking = assistant.thinking,
                effort = if (assistant.thinking) profile.effort else null,
                maxTokens = profile.maxTokens,
                temperature = if (!assistant.thinking) {
                    if (session.modeId == "create") session.temperature ?: 1.0 else null
                } else null,
                tools = tools,
                safetyCheck = profile.safetyCheck,
                title = profile.sameStreamTitle && isFirstRound && session.title.isBlank(),
            )
            val hasFiles = messages.any { message ->
                (message["content"] as? kotlinx.serialization.json.JsonArray)
                    ?.any { block -> (block as? kotlinx.serialization.json.JsonObject)?.str("type") in setOf("image", "document") } == true
            }
            val accumulator = ReplyAccumulator()
            var streamTitle: String? = null
            var lastUiUpdate = 0L
            try {
                client.streamMessage(apiKey, request, hasFiles).collect { event ->
                    accumulator.apply(event, System.currentTimeMillis())
                    event.title()?.let { streamTitle = it }
                    val now = System.currentTimeMillis()
                    if (now - lastUiUpdate >= 40 || event.type == "message_stop") {
                        lastUiUpdate = now
                        applyAssistantBlocks(
                            session.id,
                            assistant.id,
                            accumulator.blockList(),
                            accumulator.usage,
                            "streaming",
                            streamTitle,
                        )
                    }
                }
                val status = when (accumulator.stopReason) {
                    "max_tokens" -> "done"
                    else -> "done"
                }
                finishAssistant(
                    sessionId = session.id,
                    messageId = assistant.id,
                    blocks = accumulator.finish(status, System.currentTimeMillis()),
                    usage = accumulator.usage,
                    status = status,
                    stopReason = accumulator.stopReason,
                    streamTitle = streamTitle,
                )
            } catch (cancel: CancellationException) {
                withContext(NonCancellable) {
                    finishAssistant(
                        sessionId = session.id,
                        messageId = assistant.id,
                        blocks = accumulator.finish("stopped", System.currentTimeMillis()),
                        usage = accumulator.usage,
                        status = "stopped",
                        stopReason = accumulator.stopReason,
                        streamTitle = streamTitle,
                    )
                }
                throw cancel
            } catch (error: Throwable) {
                val message = error.message?.takeIf { it.isNotBlank() } ?: "请求失败"
                val blocks = accumulator.finish("error", System.currentTimeMillis()).toMutableList()
                blocks.add(
                    buildJsonObject {
                        put("type", "text")
                        put(
                            "text",
                            if (getReplyText(blocks).isBlank()) message else "\n\n[$message]",
                        )
                        put("isTemplate", true)
                    }
                )
                finishAssistant(
                    sessionId = session.id,
                    messageId = assistant.id,
                    blocks = blocks,
                    usage = accumulator.usage,
                    status = "error",
                    stopReason = accumulator.stopReason,
                    streamTitle = streamTitle,
                    error = LocalError(
                        kind = if (error is ApiException) "http" else "network",
                        message = message,
                        status = (error as? ApiException)?.status,
                        retryable = true,
                    ),
                )
                notify(userMessageForError(message))
            } finally {
                streamJob = null
                streamSessionId = null
                streamMessageId = null
            }
        }
    }

    private fun applyAssistantBlocks(
        sessionId: String,
        messageId: String,
        blocks: List<kotlinx.serialization.json.JsonObject>,
        usage: LocalUsage?,
        status: String,
        streamTitle: String?,
    ) {
        val active = _state.value.active ?: return
        if (active.id != sessionId) return
        val messages = active.messages.map { message ->
            if (message.id == messageId) {
                message.copy(
                    status = status,
                    blocks = blocks,
                    usage = usage ?: message.usage,
                )
            } else {
                message
            }
        }
        var updated = active.copy(
            messages = messages,
            updatedAt = System.currentTimeMillis(),
            title = active.title.takeIf { it.isNotBlank() } ?: streamTitle ?: active.title,
        )
        _state.value = _state.value.copy(active = updated, sessions = summaries())
    }

    private fun finishAssistant(
        sessionId: String,
        messageId: String,
        blocks: List<kotlinx.serialization.json.JsonObject>,
        usage: LocalUsage?,
        status: String,
        stopReason: String?,
        streamTitle: String?,
        error: LocalError? = null,
    ) {
        val active = _state.value.active
        val base = if (active?.id == sessionId) active else repository.load(sessionId) ?: return
        val messages = base.messages.map { message ->
            if (message.id == messageId) {
                message.copy(
                    status = status,
                    blocks = blocks,
                    usage = usage ?: message.usage,
                    stopReason = stopReason,
                    error = error,
                    prefix = error == null,
                )
            } else {
                message
            }
        }
        var updated = base.copy(
            messages = messages,
            updatedAt = System.currentTimeMillis(),
            title = base.title.takeIf { it.isNotBlank() } ?: streamTitle ?: base.title,
        )
        repository.save(updated)
        _state.value = _state.value.copy(
            active = if (active?.id == sessionId) updated else active,
            streaming = false,
            sessions = summaries(),
        )
        // 创作模式：标题与采样参数互斥，回答结束后独立生成标题。
        if (updated.modeId == "create" && updated.title.isBlank()) {
            generateTitle(updated, messageId, blocks)
        }
        maybeAutoMemory(updated)
        maybeAutoRead(blocks)
    }

    private fun generateTitle(session: LocalSession, messageId: String, blocks: List<kotlinx.serialization.json.JsonObject>) {
        val apiKey = settings.apiKey() ?: return
        val question = session.messages.firstOrNull { it.role == "user" }?.content?.trim().orEmpty()
        if (question.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val request = buildMessageRequest(
                    model = ChatModel.Flash,
                    system = TITLE_SYSTEM_PROMPT,
                    messages = listOf(
                        buildJsonObject {
                            put("role", "user")
                            put("content", question.take(300))
                        }
                    ),
                    thinking = false,
                    maxTokens = 64,
                    temperature = 1.0,
                    tools = emptyList(),
                    safetyCheck = false,
                    title = false,
                )
                val text = StringBuilder()
                client.streamMessage(apiKey, request).collect { event ->
                    event.textDelta()?.let { text.append(it) }
                }
                val title = text.lineSequence().firstOrNull().orEmpty()
                    .trim()
                    .trim('"', '\'', '「', '」', '『', '』')
                    .trim()
                if (title.isNotBlank()) {
                    val latest = repository.load(session.id) ?: return@runCatching
                    val updated = latest.copy(title = title, updatedAt = System.currentTimeMillis())
                    repository.save(updated)
                    if (_state.value.active?.id == session.id) {
                        _state.value = _state.value.copy(active = updated, sessions = summaries())
                    } else {
                        _state.value = _state.value.copy(sessions = summaries())
                    }
                }
            }
        }
    }

    private fun maybeAutoRead(blocks: List<kotlinx.serialization.json.JsonObject>) {
        // 朗读由 UI 层订阅状态后调用 TTS；这里只保留开关语义。
    }

    // -----------------------------------------------------------------------
    // 上下文整理
    // -----------------------------------------------------------------------

    fun compactContext() {
        val active = _state.value.active ?: return
        val apiKey = settings.apiKey() ?: run { notify("请先填写 API Key"); return }
        viewModelScope.launch {
            notify("正在整理上下文…")
            runCatching {
                val prompt = buildSummaryPrompt(active.visibleMessages(), active.memory)
                    ?: error("还没有可整理的对话内容")
                val request = buildMessageRequest(
                    model = ChatModel.Flash,
                    system = SUMMARY_SYSTEM,
                    messages = listOf(
                        buildJsonObject {
                            put("role", "user")
                            put("content", prompt)
                        }
                    ),
                    thinking = false,
                    maxTokens = SUMMARY_MAX_TOKENS,
                    temperature = 0.3,
                    tools = emptyList(),
                    safetyCheck = false,
                    title = false,
                )
                val text = StringBuilder()
                client.streamMessage(apiKey, request).collect { event ->
                    event.textDelta()?.let { text.append(it) }
                }
                text.toString().trim()
            }.onSuccess { memory ->
                if (memory.isBlank()) {
                    notify("上下文整理失败，请稍后再试")
                    return@onSuccess
                }
                val latest = repository.load(active.id) ?: return@onSuccess
                val updated = latest.copy(memory = memory, updatedAt = System.currentTimeMillis())
                repository.save(updated)
                if (_state.value.active?.id == active.id) {
                    _state.value = _state.value.copy(active = updated)
                }
                notify("上下文已整理")
            }.onFailure {
                notify("上下文整理失败，请稍后再试")
            }
        }
    }

    fun clearMemory() {
        val active = _state.value.active ?: return
        val updated = active.copy(memory = null)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
        notify("已清除长期记忆")
    }

    private fun maybeAutoMemory(session: LocalSession) {
        val current = _state.value.settings
        if (!current.contextManagerEnabled || !current.autoMemory) return
        val usage = analyzeSessionContext(
            session,
            ContextBudgetId.from(current.contextBudget),
            true,
        )
        if (!usage.shouldCompact) return
        val apiKey = settings.apiKey() ?: return
        viewModelScope.launch {
            runCatching {
                val prompt = buildSummaryPrompt(session.visibleMessages(), session.memory) ?: return@runCatching
                val request = buildMessageRequest(
                    model = ChatModel.Flash,
                    system = SUMMARY_SYSTEM,
                    messages = listOf(buildJsonObject { put("role", "user"); put("content", prompt) }),
                    thinking = false,
                    maxTokens = SUMMARY_MAX_TOKENS,
                    temperature = 0.3,
                    tools = emptyList(),
                    safetyCheck = false,
                    title = false,
                )
                val text = StringBuilder()
                client.streamMessage(apiKey, request).collect { event ->
                    event.textDelta()?.let { text.append(it) }
                }
                val memory = text.toString().trim()
                if (memory.isNotBlank()) {
                    val latest = repository.load(session.id) ?: return@runCatching
                    repository.save(latest.copy(memory = memory, updatedAt = System.currentTimeMillis()))
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 设置
    // -----------------------------------------------------------------------

    fun setApiKey(value: String) {
        settings.setApiKey(value)
        refreshSettings()
        if (settings.hasApiKey()) verifyKey() else notify("API Key 不能为空")
    }

    fun setThinking(value: Boolean) {
        settings.thinking = value
        refreshSettings()
    }

    fun setSearch(value: Boolean) {
        settings.search = value
        refreshSettings()
    }

    fun setTheme(value: String) {
        settings.theme = value
        refreshSettings()
    }

    fun setLocale(value: String) {
        settings.locale = value
        refreshSettings()
    }

    fun setFontSizeScale(value: Float) {
        settings.fontSizeScale = value
        refreshSettings()
    }

    fun setFontSizeFollowSystem(value: Boolean) {
        settings.fontSizeFollowSystem = value
        refreshSettings()
    }

    fun setTtsVoice(value: String) {
        settings.ttsVoice = value
        refreshSettings()
    }

    fun setAutoReadAloud(value: Boolean) {
        settings.autoReadAloud = value
        refreshSettings()
    }

    fun setUserName(value: String) {
        settings.userName = value
        refreshSettings()
    }

    fun setAvatar(uri: Uri?) {
        if (uri == null) {
            settings.avatarPath?.let { java.io.File(it).delete() }
            settings.avatarPath = null
            refreshSettings()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null) {
                notify("图片读取失败或过大，请换一张试试")
                return@launch
            }
            val file = java.io.File(getApplication<Application>().filesDir, "avatar")
            runCatching { file.writeBytes(bytes) }.onSuccess {
                settings.avatarPath = file.absolutePath
                refreshSettings()
            }
        }
    }

    fun setThinkingAutoCollapse(value: Boolean) {
        settings.thinkingAutoCollapse = value
        refreshSettings()
    }

    fun setDefaultMode(mode: ModeId) {
        settings.defaultMode = mode.wire
        refreshSettings()
        if (_state.value.active == null && _state.value.settings.showModeSelector) {
            _state.value = _state.value.copy(welcomeMode = mode)
        }
    }

    fun setCreateModelTier(tier: CreateTier) {
        settings.createModelTier = tier.wire
        refreshSettings()
        if (_state.value.active == null) {
            _state.value = _state.value.copy(welcomeCreateTier = tier)
        }
    }

    fun setShowModeSelector(value: Boolean) {
        settings.showModeSelector = value
        refreshSettings()
        if (value && _state.value.active == null) {
            _state.value = _state.value.copy(welcomeMode = ModeId.from(settings.defaultMode))
        }
    }

    fun setHaptics(value: Boolean) {
        settings.haptics = value
        refreshSettings()
    }

    fun setContextBudget(id: ContextBudgetId) {
        settings.contextBudget = id.wire
        refreshSettings()
    }

    fun setContextManagerEnabled(value: Boolean) {
        settings.contextManagerEnabled = value
        refreshSettings()
    }

    fun setAutoMemory(value: Boolean) {
        settings.autoMemory = value
        refreshSettings()
    }

    fun setLocation(value: String?) {
        settings.location = value
        refreshSettings()
    }

    fun savePreset(id: String?, name: String, system: String) {
        if (name.isBlank() || system.isBlank()) return
        settings.savePreset(
            LocalPreset(
                id = id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                system = system.trim(),
            )
        )
        _state.value = _state.value.copy(presets = settings.presets())
    }

    fun deletePreset(id: String) {
        if (id == BUILTIN_PRESET_ID) return
        settings.deletePreset(id)
        _state.value = _state.value.copy(
            presets = settings.presets(),
            welcomePreset = _state.value.welcomePreset?.takeIf { it.id != id },
        )
    }

    private fun refreshSettings() {
        _state.value = _state.value.copy(settings = snapshotSettings())
    }

    private fun snapshotSettings() = SettingsState(
        hasApiKey = settings.hasApiKey(),
        locale = settings.locale,
        theme = settings.theme,
        ttsVoice = settings.ttsVoice,
        autoReadAloud = settings.autoReadAloud,
        thinking = settings.thinking,
        search = settings.search,
        userName = settings.userName,
        avatarPath = settings.avatarPath,
        thinkingAutoCollapse = settings.thinkingAutoCollapse,
        fontSizeScale = settings.fontSizeScale,
        fontSizeFollowSystem = settings.fontSizeFollowSystem,
        defaultMode = settings.defaultMode,
        createModelTier = settings.createModelTier,
        showModeSelector = settings.showModeSelector,
        haptics = settings.haptics,
        contextBudget = settings.contextBudget,
        contextManagerEnabled = settings.contextManagerEnabled,
        autoMemory = settings.autoMemory,
        location = settings.location,
    )

    private fun verifyKey() {
        val apiKey = settings.apiKey() ?: return
        viewModelScope.launch {
            runCatching { client.verifyKey(apiKey) }
                .onFailure { notify("API Key 无效，请检查后重试：${it.message}") }
        }
    }

    fun loadBalance() {
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            _state.value = _state.value.copy(balance = BalanceState(error = "填入 API Key 后可查询余额"))
            return
        }
        _state.value = _state.value.copy(balance = _state.value.balance.copy(loading = true, error = null))
        viewModelScope.launch {
            runCatching { client.fetchBalance(apiKey) }
                .onSuccess { result ->
                    _state.value = _state.value.copy(
                        balance = BalanceState(
                            loading = false,
                            available = result.available,
                            balances = result.balances,
                        )
                    )
                }
                .onFailure { error ->
                    _state.value = _state.value.copy(
                        balance = BalanceState(loading = false, error = userMessageForError(error.message))
                    )
                }
        }
    }

    // -----------------------------------------------------------------------
    // 导入 / 导出
    // -----------------------------------------------------------------------

    fun exportArchive(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = repository.archiveBytes()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("无法写入文件")
            }.onSuccess {
                notify("已导出全部会话（Portable v3）")
            }.onFailure {
                notify("导出失败：${it.message}")
            }
        }
    }

    fun exportSession(id: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val session = repository.load(id) ?: error("会话不存在")
                val portable = session.toPortable()
                val bundle = io.github.citynanflower.deepseekchat.archive.PortableBundle(
                    sessions = listOf(portable),
                    index = listOf(
                        io.github.citynanflower.deepseekchat.archive.PortableIndexEntry(
                            id = portable.id,
                            title = portable.title,
                            pinned = false,
                            message_count = portable.messages.size,
                            inserted_at = portable.inserted_at,
                            updated_at = portable.updated_at,
                        )
                    ),
                    images = emptyMap(),
                )
                val out = java.io.ByteArrayOutputStream()
                PortableArchive.write(bundle, out)
                getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?.use { it.write(out.toByteArray()) } ?: error("无法写入文件")
            }.onSuccess {
                notify("已导出 1 个会话（Portable v3）")
            }.onFailure {
                notify("导出失败：${it.message}")
            }
        }
    }

    fun allSessions(): List<LocalSession> = repository.list()

    fun showNotice(message: String) {
        notify(message)
    }

    // -----------------------------------------------------------------------
    // 语音输入（按住说话）
    // -----------------------------------------------------------------------

    fun startVoiceInput() {
        notify("语音输入准备中")
    }

    fun stopVoiceInput(cancelled: Boolean) {
        // 录音链路在 P0 语音任务中接入。
    }

    fun importArchive(uri: Uri) {
        _state.value = _state.value.copy(importing = true)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: error("无法读取文件")
                val bundle = PortableArchive.read(bytes.inputStream())
                repository.replaceAll(bundle)
                bundle
            }.onSuccess { bundle ->
                _state.value = _state.value.copy(
                    importing = false,
                    active = null,
                    sessions = summaries(),
                    input = "",
                    attachments = emptyList(),
                    notice = "已导入 ${bundle.sessions.size} 个会话",
                )
            }.onFailure {
                _state.value = _state.value.copy(
                    importing = false,
                    notice = "导入失败：${it.message}",
                )
            }
        }
    }

    // -----------------------------------------------------------------------
    // 错误提示 / 通知
    // -----------------------------------------------------------------------

    fun consumeNotice() {
        _state.value = _state.value.copy(notice = null)
    }

    private fun notify(message: String) {
        _state.value = _state.value.copy(notice = message)
    }

    private fun userMessageForError(message: String?): String {
        val text = message?.takeIf { it.isNotBlank() } ?: return "网络异常，请检查你的网络状况"
        return when {
            text.contains("Insufficient Balance", true) -> "账户余额不足，请充值后重试"
            text.contains("invalid api key", true) || text.contains("401") -> "API Key 无效或已失效"
            text.contains("429", true) || text.contains("rate", true) -> "请求过于频繁，请稍后再试"
            else -> text
        }
    }

    // -----------------------------------------------------------------------
    // 内部
    // -----------------------------------------------------------------------

    private fun createSessionFromWelcome(): LocalSession {
        val welcome = _state.value
        val mode = if (welcome.settings.showModeSelector) welcome.welcomeMode else ModeId.from(welcome.settings.defaultMode)
        val tier = createTier(welcome.settings.createModelTier)
        val preset = welcome.welcomePreset
        val session = repository.newSession(
            modeId = mode.wire,
            createModel = if (mode == ModeId.Create) {
                if (tier == CreateTier.Pro) ChatModel.Pro.wire else ChatModel.Flash.wire
            } else null,
            preset = if (mode == ModeId.Create) preset else null,
            genreId = if (mode == ModeId.Create) welcome.welcomeGenreId else null,
            temperature = if (mode == ModeId.Create) welcome.welcomeTemperature else null,
        )
        repository.save(session)
        return session
    }

    private fun activeProfile(): ModeProfile {
        val active = _state.value.active
        return if (active != null) {
            resolveSessionProfile(active.modeId, active.createModel)
        } else {
            val welcome = _state.value
            val mode = if (welcome.settings.showModeSelector) welcome.welcomeMode
            else ModeId.from(welcome.settings.defaultMode)
            resolveSessionProfile(
                mode.wire,
                if (mode == ModeId.Create) {
                    if (createTier(welcome.settings.createModelTier) == CreateTier.Pro) {
                        ChatModel.Pro.wire
                    } else ChatModel.Flash.wire
                } else null,
            )
        }
    }

    private fun summaries(): List<SessionSummary> = repository.list().map { session ->
        SessionSummary(
            id = session.id,
            title = session.title.ifBlank { "新对话" },
            updatedAt = session.updatedAt,
            pinned = session.pinned,
            messageCount = session.messages.size,
        )
    }

    private fun initialWelcomeMode(): ModeId {
        if (!settings.showModeSelector) return ModeId.from(settings.defaultMode)
        return ModeId.from(settings.lastWelcomeMode.ifBlank { settings.defaultMode })
    }

    private fun createTier(value: String): CreateTier =
        CreateTier.entries.firstOrNull { it.wire == value } ?: CreateTier.Flash
}
