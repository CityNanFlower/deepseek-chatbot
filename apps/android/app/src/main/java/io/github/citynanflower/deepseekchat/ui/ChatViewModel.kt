package io.github.citynanflower.deepseekchat.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.citynanflower.deepseekchat.api.ChatModel
import io.github.citynanflower.deepseekchat.api.DeepSeekClient
import io.github.citynanflower.deepseekchat.api.MessageUsage
import io.github.citynanflower.deepseekchat.api.StreamEvent
import io.github.citynanflower.deepseekchat.api.assistantMessageParam
import io.github.citynanflower.deepseekchat.api.buildMessageRequest
import io.github.citynanflower.deepseekchat.api.stopReason
import io.github.citynanflower.deepseekchat.api.textDelta
import io.github.citynanflower.deepseekchat.api.thinkingDelta
import io.github.citynanflower.deepseekchat.api.title
import io.github.citynanflower.deepseekchat.api.usage
import io.github.citynanflower.deepseekchat.api.userMessageParam
import io.github.citynanflower.deepseekchat.archive.PortableArchive
import io.github.citynanflower.deepseekchat.archive.PortableExtension
import io.github.citynanflower.deepseekchat.archive.PortableMessage
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.archive.nowIso
import io.github.citynanflower.deepseekchat.archive.requestFragment
import io.github.citynanflower.deepseekchat.archive.requestText
import io.github.citynanflower.deepseekchat.archive.responseFragment
import io.github.citynanflower.deepseekchat.archive.responseText
import io.github.citynanflower.deepseekchat.archive.templateFragment
import io.github.citynanflower.deepseekchat.archive.thinkFragment
import io.github.citynanflower.deepseekchat.archive.visibleMessages
import io.github.citynanflower.deepseekchat.data.SessionRepository
import io.github.citynanflower.deepseekchat.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SessionSummary(
    val id: String,
    val title: String,
    val updatedAt: String,
)

data class ChatUiState(
    val sessions: List<SessionSummary> = emptyList(),
    val active: PortableSession? = null,
    val input: String = "",
    val streaming: Boolean = false,
    val hasApiKey: Boolean = false,
    val thinking: Boolean = true,
    val search: Boolean = false,
    val welcomeMode: String = "chat",
    val notice: String? = null,
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = SettingsStore(application)
    private val repository = SessionRepository(application)
    private val client = DeepSeekClient()

    private val _state = MutableStateFlow(
        ChatUiState(
            sessions = repository.list().map { it.summary() },
            hasApiKey = !settings.apiKey().isNullOrBlank(),
            thinking = settings.thinking,
            search = settings.search,
            welcomeMode = settings.lastMode,
        )
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var streamJob: Job? = null

    fun newChat() {
        if (_state.value.streaming) return
        _state.value = _state.value.copy(active = null, input = "", notice = null)
    }

    fun openSession(id: String) {
        if (_state.value.streaming) return
        val session = repository.load(id) ?: return
        _state.value = _state.value.copy(active = session, input = "", notice = null)
    }

    fun deleteSession(id: String) {
        if (_state.value.streaming) return
        repository.delete(id)
        _state.value = _state.value.copy(
            sessions = repository.list().map { it.summary() },
            active = if (_state.value.active?.id == id) null else _state.value.active,
        )
    }

    fun setInput(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun setApiKey(value: String) {
        settings.setApiKey(value)
        _state.value = _state.value.copy(
            hasApiKey = !settings.apiKey().isNullOrBlank(),
            notice = if (settings.apiKey().isNullOrBlank()) "API Key 不能为空" else null,
        )
    }

    fun setThinking(value: Boolean) {
        settings.thinking = value
        _state.value = _state.value.copy(thinking = value)
    }

    fun setSearch(value: Boolean) {
        settings.search = value
        _state.value = _state.value.copy(search = value)
    }

    fun setWelcomeMode(mode: String) {
        if (_state.value.active != null) return
        settings.lastMode = mode
        _state.value = _state.value.copy(welcomeMode = mode)
    }

    fun consumeNotice() {
        _state.value = _state.value.copy(notice = null)
    }

    fun stop() {
        streamJob?.cancel()
        streamJob = null
    }

    fun send() {
        val current = _state.value
        if (current.streaming) return
        val text = current.input.trim()
        if (text.isEmpty()) return
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            _state.value = current.copy(notice = "请先在设置中填写 API Key")
            return
        }
        val session = current.active ?: repository.newSession(current.welcomeMode)
        val path = session.visibleMessages()
        val parentId = path.lastOrNull()?.id
        val maxId = session.messages.maxOfOrNull { it.id } ?: 0
        val now = nowIso()
        val user = PortableMessage(
            id = maxId + 1,
            parent_id = parentId,
            role = "USER",
            status = "FINISHED",
            inserted_at = now,
            fragments = listOf(requestFragment(text)),
        )
        val thinking = if ((session.extension?.mode_id ?: "chat") == "create") false else current.thinking
        val search = (session.extension?.mode_id ?: "chat") == "chat" && current.search
        val assistant = PortableMessage(
            id = maxId + 2,
            parent_id = user.id,
            role = "ASSISTANT",
            status = "WIP",
            thinking_enabled = thinking,
            search_enabled = search,
            inserted_at = now,
            fragments = emptyList(),
        )
        val title = session.title ?: text.replace('\n', ' ').take(24)
        val updated = session.copy(
            title = title,
            updated_at = now,
            current_message_id = assistant.id,
            messages = session.messages + user + assistant,
        )
        repository.save(updated)
        _state.value = current.copy(
            active = updated,
            input = "",
            streaming = true,
            sessions = repository.list().map { it.summary() },
            notice = null,
        )
        startStream(updated, apiKey, thinking, search)
    }

    private fun startStream(
        session: PortableSession,
        apiKey: String,
        thinking: Boolean,
        search: Boolean,
    ) {
        streamJob = viewModelScope.launch {
            val mode = session.extension?.mode_id ?: "chat"
            val model = if (mode == "expert") ChatModel.Pro else ChatModel.Flash
            val visible = session.visibleMessages().dropLast(1)
            val history = visible.mapNotNull { message ->
                when (message.role) {
                    "USER" -> userMessageParam(message.requestText())
                    "ASSISTANT" -> message.responseText().takeIf { it.isNotBlank() }
                        ?.let { assistantMessageParam(it) }
                    else -> null
                }
            }
            val tools = when (mode) {
                "chat" -> buildList {
                    add("deepseek_read_url")
                    if (search) add("deepseek_web_search")
                }
                else -> emptyList()
            }
            val request = buildMessageRequest(
                model = model,
                system = "该助手为DeepSeek，由深度求索公司创造。",
                messages = history,
                thinking = thinking,
                effort = if (thinking) "high" else null,
                maxTokens = when (mode) {
                    "expert" -> 32_768
                    "create" -> 8_192
                    else -> null
                },
                temperature = if (mode == "create" && !thinking) 1.0 else null,
                tools = tools,
                safetyCheck = mode != "create",
                title = mode != "create" && session.title.isNullOrBlank(),
            )
            var text = ""
            var think = ""
            var usage: MessageUsage? = null
            var stopReason: String? = null
            var streamTitle: String? = null
            try {
                client.streamMessage(apiKey, request).collect { event ->
                    event.textDelta()?.let { delta ->
                        text += delta
                        updateAssistant(session.id, text, think, usage, "WIP")
                    }
                    event.thinkingDelta()?.let { delta ->
                        think += delta
                        updateAssistant(session.id, text, think, usage, "WIP")
                    }
                    event.usage()?.let { usage = it }
                    event.stopReason()?.let { stopReason = it }
                    event.title()?.let { streamTitle = it }
                }
                val status = when {
                    stopReason == "refusal" -> "CONTENT_FILTER"
                    stopReason == "max_tokens" -> "INCOMPLETE"
                    else -> "FINISHED"
                }
                finishAssistant(session.id, text, think, usage, status, streamTitle)
            } catch (cancel: CancellationException) {
                finishAssistant(session.id, text, think, usage, "INCOMPLETE", streamTitle)
                throw cancel
            } catch (error: Throwable) {
                val message = error.message ?: "请求失败"
                val withNotice = if (text.isBlank()) {
                    templateFragment(message)
                } else {
                    templateFragment("\n\n[$message]")
                }
                finishAssistant(
                    sessionId = session.id,
                    text = text,
                    thinking = think,
                    usage = usage,
                    status = "FAILED",
                    streamTitle = streamTitle,
                    extraFragment = withNotice,
                )
                _state.value = _state.value.copy(notice = message, streaming = false)
            } finally {
                if (streamJob === coroutineContext[Job]) {
                    streamJob = null
                }
            }
        }
    }

    private fun updateAssistant(
        sessionId: String,
        text: String,
        thinking: String,
        usage: MessageUsage?,
        status: String,
    ) {
        val active = _state.value.active ?: return
        if (active.id != sessionId) return
        val messages = active.messages.map { message ->
            if (message.role == "ASSISTANT" && message.id == active.current_message_id) {
                message.copy(
                    status = status,
                    accumulated_token_usage = usage?.total ?: message.accumulated_token_usage,
                    fragments = fragments(text, thinking),
                )
            } else {
                message
            }
        }
        _state.value = _state.value.copy(active = active.copy(messages = messages))
    }

    private fun finishAssistant(
        sessionId: String,
        text: String,
        thinking: String,
        usage: MessageUsage?,
        status: String,
        streamTitle: String?,
        extraFragment: kotlinx.serialization.json.JsonObject? = null,
    ) {
        val active = _state.value.active ?: return
        if (active.id != sessionId) return
        val messages = active.messages.map { message ->
            if (message.role == "ASSISTANT" && message.id == active.current_message_id) {
                message.copy(
                    status = status,
                    accumulated_token_usage = usage?.total ?: message.accumulated_token_usage,
                    fragments = fragments(text, thinking) + listOfNotNull(extraFragment),
                )
            } else {
                message
            }
        }
        val session = active.copy(
            title = active.title?.takeIf { it.isNotBlank() } ?: streamTitle,
            updated_at = nowIso(),
            messages = messages,
        )
        repository.save(session)
        _state.value = _state.value.copy(
            active = session,
            streaming = false,
            sessions = repository.list().map { it.summary() },
        )
    }

    private fun fragments(text: String, thinking: String): List<kotlinx.serialization.json.JsonObject> =
        buildList {
            if (thinking.isNotBlank()) add(thinkFragment(thinking))
            if (text.isNotBlank()) add(responseFragment(text))
        }

    fun exportArchive(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = repository.archiveBytes()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(bytes)
                } ?: error("无法写入文件")
            }.onSuccess {
                _state.value = _state.value.copy(notice = "已导出全部会话（Portable v3）")
            }.onFailure {
                _state.value = _state.value.copy(notice = "导出失败：${it.message}")
            }
        }
    }

    fun importArchive(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: error("无法读取文件")
                val bundle = PortableArchive.read(bytes.inputStream())
                repository.replaceAll(bundle)
                bundle
            }.onSuccess { bundle ->
                _state.value = _state.value.copy(
                    active = null,
                    sessions = repository.list().map { it.summary() },
                    notice = "已导入 ${bundle.sessions.size} 个会话",
                )
            }.onFailure {
                _state.value = _state.value.copy(notice = "导入失败：${it.message}")
            }
        }
    }

    fun renameSession(id: String, title: String) {
        val session = repository.load(id) ?: return
        val updated = session.copy(title = title.trim().ifBlank { null }, updated_at = nowIso())
        repository.save(updated)
        _state.value = _state.value.copy(
            sessions = repository.list().map { it.summary() },
            active = if (_state.value.active?.id == id) updated else _state.value.active,
        )
    }

    private fun PortableSession.summary(): SessionSummary = SessionSummary(
        id = id,
        title = title?.takeIf { it.isNotBlank() } ?: "新对话",
        updatedAt = updated_at,
    )
}
