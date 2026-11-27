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
import io.github.citynanflower.deepseekchat.chat.MAX_AUTO_CONTINUE_SEGMENTS
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.ModeProfile
import io.github.citynanflower.deepseekchat.chat.PRO_WEB_SEARCH_MAX_USES
import io.github.citynanflower.deepseekchat.chat.ReplyAccumulator
import io.github.citynanflower.deepseekchat.chat.TITLE_SYSTEM_PROMPT
import io.github.citynanflower.deepseekchat.chat.ThinkingMode
import io.github.citynanflower.deepseekchat.chat.ToolMode
import io.github.citynanflower.deepseekchat.chat.buildSystemPrompt
import io.github.citynanflower.deepseekchat.chat.buildLatestReminder
import io.github.citynanflower.deepseekchat.chat.normalizeCitationMarks
import io.github.citynanflower.deepseekchat.chat.getContextRounds
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.chat.minorCurfewActive
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.chat.supportsSearch
import io.github.citynanflower.deepseekchat.chat.thinkingEnabled
import io.github.citynanflower.deepseekchat.chat.toLocalUsage
import io.github.citynanflower.deepseekchat.chat.toRequestMessages
import io.github.citynanflower.deepseekchat.context.BUDGET_CUSTOM
import io.github.citynanflower.deepseekchat.context.BUDGET_FOLLOW
import io.github.citynanflower.deepseekchat.context.budgetLimitsOverride
import io.github.citynanflower.deepseekchat.context.customLimits
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.SUMMARY_MAX_TOKENS
import io.github.citynanflower.deepseekchat.context.SUMMARY_SYSTEM
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.context.HARD_CONTEXT_WINDOW
import io.github.citynanflower.deepseekchat.context.buildSummaryPrompt
import io.github.citynanflower.deepseekchat.context.estimateRequestTokens
import io.github.citynanflower.deepseekchat.context.memoryCooldownState
import io.github.citynanflower.deepseekchat.context.resolveContextBudget
import io.github.citynanflower.deepseekchat.data.AttachmentStore
import io.github.citynanflower.deepseekchat.data.SessionRepository
import io.github.citynanflower.deepseekchat.data.SettingsStore
import io.github.citynanflower.deepseekchat.data.SharedRecord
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

/** 语音输入状态（对齐 Web useVoiceInput：idle/recording/transcribing） */
enum class VoiceInputStatus { Idle, Recording, Transcribing }

data class VoiceInputState(
    val status: VoiceInputStatus = VoiceInputStatus.Idle,
    /** 本次录音已录秒数，只在录音中递增 */
    val seconds: Int = 0,
    /** 按住期间上滑超过阈值：松手取消而不是发送 */
    val armed: Boolean = false,
) {
    val recording: Boolean get() = status == VoiceInputStatus.Recording
}

/** 语音通话轮次的请求覆写：固定关思考、搜索按需、情景尾注只影响本轮 */
data class VoiceTurnOverrides(
    val thinking: Boolean,
    val search: Boolean,
    val systemSuffix: String?,
)

data class SettingsState(
    val hasApiKey: Boolean = false,
    val onboarded: Boolean = false,
    val locale: String = "system",
    val theme: String = "system",
    val ttsVoice: String = "stella",
    val autoReadAloud: Boolean = false,
    val thinking: Boolean = false,
    val search: Boolean = false,
    val userName: String = "",
    val avatarPath: String? = null,
    val thinkingAutoCollapse: Boolean = false,
    val fontSizeLevel: Int = SettingsStore.STANDARD_FONT_LEVEL,
    val fontSizeFollowSystem: Boolean = true,
    val defaultMode: String = "chat",
    val createModelTier: String = "flash",
    val showModeSelector: Boolean = true,
    val haptics: Boolean = true,
    val minorMode: Boolean = false,
    val birthYear: Int = 0,
    val birthMonth: Int = 0,
    val contextBudget: String = "follow",
    val contextBudgetCustomK: Int = 128,
    val contextManagerEnabled: Boolean = false,
    val autoMemory: Boolean = false,
    val location: String? = null,
    /** 创作模式全局温度（个性化里调整，0.85–1.00） */
    val createTemperature: Double = 1.0,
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
    /** 正在「修改输入」：输入卡显示 修改输入 + 关闭键；取消时恢复进入前的草稿 */
    val editing: Boolean = false,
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
    /** 正在「修改」的用户消息 id；发送时改为同父新版本并重新生成 */
    private var editingMessageId: String? = null
    /** 草稿按目标保存："" = 欢迎页；会话 id = 会话内。 */
    private val drafts = HashMap<String, Pair<String, List<DraftAttachment>>>()

    /** 供语音引擎访问的上下文（震动反馈等） */
    val appContext: android.content.Context get() = getApplication()

    fun apiKey(): String? = settings.apiKey()

    fun notify(message: String) {
        // 统一在出口翻译：toast 里的系统文案在英文界面不再回退中文
        _state.value = _state.value.copy(notice = io.github.citynanflower.deepseekchat.ui.i18n.tr(message))
    }

    // -----------------------------------------------------------------------
    // 语音：输入 / 朗读 / 通话
    // -----------------------------------------------------------------------

    private val _voiceInput = MutableStateFlow(VoiceInputState())
    val voiceInput: StateFlow<VoiceInputState> = _voiceInput.asStateFlow()

    private var voiceRecorder: io.github.citynanflower.deepseekchat.voice.VoiceRecorder? = null
    private var voiceOperation = 0
    private var voiceHoldMode = false
    private var voiceSecondsJob: Job? = null
    private var voiceStartedAt = 0L

    private val readAloud = io.github.citynanflower.deepseekchat.voice.ReadAloudManager(client)
    val readAloudState: StateFlow<io.github.citynanflower.deepseekchat.voice.ReadAloudState> =
        readAloud.state

    private var lastAutoReadId: String? = null

    private val voiceCall = io.github.citynanflower.deepseekchat.voice.VoiceCallManager(this)
    val voiceCallState: StateFlow<io.github.citynanflower.deepseekchat.voice.VoiceCallState> =
        voiceCall.state

    /** 供通话引擎使用的内部通道 */
    internal suspend fun transcribeAudio(apiKey: String, audio: ByteArray): String =
        client.transcribe(apiKey, audio)

    init {
        // 时区：IP 判定，失败回落北京时间（异步，不阻塞首屏）
        viewModelScope.launch { client.refreshTimeZone() }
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
        clearEditingState()
        readAloud.stop()
        stashDraft()
        _state.value = _state.value.copy(
            active = null,
            input = "",
            attachments = emptyList(),
            editing = false,
            notice = null,
        )
        restoreDraft("")
    }

    fun openSession(id: String) {
        if (_state.value.active?.id == id) return
        if (_state.value.streaming) stop()
        clearEditingState()
        readAloud.stop()
        stashDraft()
        val session = repository.load(id) ?: return
        _state.value = _state.value.copy(active = session, editing = false, notice = null)
        restoreDraft(id)
    }

    fun closeSession() {
        if (_state.value.streaming) stop()
        clearEditingState()
        readAloud.stop()
        stashDraft()
        _state.value = _state.value.copy(active = null, input = "", attachments = emptyList(), editing = false)
        restoreDraft("")
    }

    fun deleteSession(id: String) {
        settings.deleteSharedRecord(id)
        notify("已删除对话")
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
        // 清空输入不退出「修改输入」：只有关闭键/发送才结束（否则删光文字就丢失编辑态）
        val key = draftKey()
        val current = drafts[key] ?: ("" to emptyList())
        drafts[key] = value to current.second
        _state.value = _state.value.copy(input = value)
    }

    /** 进入「修改输入」前的草稿：取消时原样恢复（用户要求保留编辑前已输入的内容）。 */
    private var preEditDraft: Pair<String, List<DraftAttachment>>? = null

    private fun clearEditingState() {
        editingMessageId = null
        preEditDraft = null
    }

    /** 用户消息「修改」：把内容回填输入框，发送后替换原提问并重新生成。 */
    fun startEditMessage(message: LocalMessage) {
        val current = _state.value
        if (current.streaming || current.importing) return
        if (message.role != "user" || current.active == null) return
        editingMessageId = message.id
        // 只在首次进入编辑时保存原草稿，避免编辑态内再次「修改」覆盖
        if (preEditDraft == null) {
            preEditDraft = current.input to current.attachments
        }
        drafts[draftKey()] = message.content to emptyList()
        _state.value = _state.value.copy(
            input = message.content,
            attachments = emptyList(),
            editing = true,
            notice = null,
        )
    }

    /** 关闭「修改输入」：清空编辑态，并把进入编辑前的输入/附件放回输入框。 */
    fun cancelEditMessage() {
        editingMessageId = null
        val restore = preEditDraft ?: ("" to emptyList())
        preEditDraft = null
        drafts[draftKey()] = restore
        _state.value = _state.value.copy(
            input = restore.first,
            attachments = restore.second,
            editing = false,
        )
    }

    /**
     * 附件上传任务（对齐 Web services/attachments.ts）：选中即开始上传，
     * 全部成功后携带 serverId 发送，不会重复上传；失败在附件上标记「上传失败」可重试。
     */
    private val uploadJobs = HashMap<String, Job>()

    fun addAttachment(uri: Uri) {
        val file = attachments.import(uri) ?: run {
            notify("无法读取该文件")
            return
        }
        val maxFiles = 50
        if (_state.value.attachments.size >= maxFiles) {
            attachments.delete(file)
            notify("上传文件最多支持 $maxFiles 个")
            return
        }
        val purpose = uploadPurposeOf(file)
        // 官方硬限制（§24.8）：图片 64MB；PDF/Word/PPT 等文档 100MB；单条消息文档 ≤20
        if (!file.isImage && _state.value.attachments.count { !it.file.isImage } >= 20) {
            attachments.delete(file)
            notify("单条消息最多 20 个文档")
            return
        }
        val maxMb = if (file.isImage) 64L else 100L
        if (file.size > maxMb * 1024L * 1024L) {
            attachments.delete(file)
            notify("单个文件最大 $maxMb MB")
            return
        }
        // 大文档预检：解析文本粗估（size/4）+ 当前上下文，超 1M 窗口直接提示，不坐等 400
        if (!file.isImage) {
            val estimated = (file.size / 4).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val session = _state.value.active
            if (session != null) {
                val usage = analyzeSessionContext(
                    session,
                    resolveContextBudget(_state.value.settings.contextBudget, session.modeId),
                    _state.value.settings.contextManagerEnabled,
                )
                if (usage.contentTokens + estimated > HARD_CONTEXT_WINDOW) {
                    attachments.delete(file)
                    notify("文档解析后约 ${estimated / 1000}K tokens，加上当前上下文会超过 1M 窗口")
                    return
                }
            }
        }
        val profile = activeProfile()
        if (file.isImage && !modelSupportsVision(profile.model)) {
            attachments.delete(file)
            notify("当前模式不支持图片附件，已取消添加")
            return
        }
        val item = DraftAttachment(file, uploading = true)
        val next = _state.value.attachments + item
        val key = draftKey()
        drafts[key] = _state.value.input to next
        _state.value = _state.value.copy(attachments = next)
        startUpload(item.file, purpose)
    }

    /** 上传 purpose：图片不传，PDF/Word/PPT 做版面解析，其余按 user_data 上传 */
    private fun uploadPurposeOf(file: LocalFile): String? {
        if (file.isImage) return null
        val ext = file.name.substringAfterLast('.', "").lowercase()
        return if (ext in setOf("pdf", "doc", "docx", "ppt", "pptx")) {
            "rich_layout_recognition"
        } else {
            "user_data"
        }
    }

    private fun startUpload(file: LocalFile, purpose: String?) {
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            markAttachment(file.id) { it.copy(uploading = false, error = "请先填写 API Key") }
            return
        }
        uploadJobs[file.id]?.cancel()
        uploadJobs[file.id] = viewModelScope.launch(Dispatchers.IO) {
            try {
                val bytes = attachments.bytes(file)
                    ?: error("无法读取本地原件")
                val uploaded = client.uploadFile(
                    apiKey = apiKey,
                    filename = file.name,
                    mimeType = file.mimeType.ifBlank { "application/octet-stream" },
                    bytes = bytes,
                    purpose = purpose,
                )
                markAttachment(file.id) {
                    it.copy(
                        uploading = false,
                        error = null,
                        file = it.file.copy(serverId = uploaded.id),
                    )
                }
            } catch (error: CancellationException) {
                // 用户移除附件：静默
            } catch (error: Throwable) {
                val message = when (error) {
                    is java.net.SocketTimeoutException -> "上传超时，请重试或移除附件"
                    is io.github.citynanflower.deepseekchat.api.ApiException ->
                        if (error.status == 413) "文件超过服务端上限" else "上传失败（${error.status}）"
                    is java.io.IOException -> "网络中断，上传失败；可重试或移除附件"
                    else -> "上传失败"
                }
                markAttachment(file.id) { it.copy(uploading = false, error = message) }
            } finally {
                uploadJobs.remove(file.id)
            }
        }
    }

    private fun markAttachment(id: String, transform: (DraftAttachment) -> DraftAttachment) {
        val key = draftKey()
        val current = _state.value.attachments
        val next = current.map { if (it.file.id == id) transform(it) else it }
        drafts[key] = _state.value.input to next
        if (_state.value.attachments == current) {
            _state.value = _state.value.copy(attachments = next)
        }
    }

    // 相册快选：MediaStore 照片 id → 附件 id（面板勾选态用；附件被移除/发送后自然失效）
    private val galleryPhotoIds = mutableMapOf<Long, String>()

    /** 面板点选照片：加入附件并记录来源；返回是否加入成功 */
    fun addGalleryPhoto(uri: Uri, photoId: Long): Boolean {
        val before = _state.value.attachments.size
        addAttachment(uri)
        val after = _state.value.attachments
        if (after.size <= before) return false
        galleryPhotoIds[photoId] = after.last().file.id
        return true
    }

    fun removeGalleryPhoto(photoId: Long) {
        galleryPhotoIds.remove(photoId)?.let { removeAttachment(it) }
    }

    fun galleryAttachmentId(photoId: Long): String? = galleryPhotoIds[photoId]

    fun removeAttachment(id: String) {
        galleryPhotoIds.entries.removeAll { it.value == id }
        uploadJobs.remove(id)?.cancel()
        val file = _state.value.attachments.firstOrNull { it.file.id == id }?.file
        file?.let { file ->
            attachments.delete(file)
            file.serverId?.let { serverId ->
                settings.apiKey()?.let { apiKey ->
                    viewModelScope.launch(Dispatchers.IO) { client.deleteFile(apiKey, serverId) }
                }
            }
        }
        val next = _state.value.attachments.filterNot { it.file.id == id }
        drafts[draftKey()] = _state.value.input to next
        _state.value = _state.value.copy(attachments = next)
    }

    fun retryAttachment(id: String) {
        val item = _state.value.attachments.firstOrNull { it.file.id == id } ?: return
        if (item.uploading) return
        markAttachment(id) { it.copy(error = null, uploading = true) }
        startUpload(item.file, uploadPurposeOf(item.file))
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

    /** 个性化里的创作温度：全局生效，所有创作模式会话共用。 */
    fun setCreateTemperature(value: Double) {
        settings.createTemperature = value.coerceIn(0.85, 1.0)
        refreshSettings()
    }

    // -----------------------------------------------------------------------
    // 发送 / 停止 / 重试 / 续写 / 分支
    // -----------------------------------------------------------------------

    fun send() {
        val current = _state.value
        if (current.streaming || current.importing) return
        if (current.settings.minorMode && minorCurfewActive(true)) {
            notify("未成年人模式：每日 20:00–6:00 不可使用")
            return
        }
        val text = current.input.trim()
        val files = current.attachments
        val editingId = editingMessageId
        if (text.isEmpty() && files.isEmpty() && editingId == null) return
        // 排队、上传中或上传失败的附件都留在输入框，全部上传成功后才能发送
        if (files.any { it.uploading || it.error != null }) return
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            notify("请先在设置中填写 API Key")
            return
        }
        val active = current.active
        if (editingId != null) {
            if (active == null) {
                clearEditingState()
                _state.value = _state.value.copy(editing = false)
            } else {
                sendEdited(active, editingId, text, apiKey)
                return
            }
        }
        val session = active ?: createSessionFromWelcome()
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val thinking = profile.thinkingEnabled(current.settings.thinking)
        val search = current.settings.search && profile.tools.supportsSearch && !current.settings.minorMode
        val now = System.currentTimeMillis()
        val parentId = session.visibleMessages().lastOrNull()?.id
        val user = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = parentId,
            role = "user",
            createdAt = now,
            content = text,
            files = files.map { it.file },
            latestReminder = buildLatestReminder(current.settings.location, current.settings.locale, client.timeZone()),
        )
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = now,
            startedAt = now,
            model = profile.model.wire,
            thinking = thinking,
            search = search,
            prefix = true,
            status = "streaming",
            blocks = emptyList(),
        )
        // 发送前预检（§B6）：管理器关闭时按全量历史估算，超 1M 直接提示，不静默截断也不坐等 400
        if (!current.settings.contextManagerEnabled) {
            val estimated = estimateRequestTokens(
                buildSystemPrompt(session, includeMemory = false),
                session.visibleMessages() + user,
            )
            if (estimated > HARD_CONTEXT_WINDOW) {
                notify("输入约 ${estimated / 1000}K tokens，超过服务端 1M 窗口；请开启「上下文与记忆」或减少历史后再发送")
                return
            }
        }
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
        // 发送时停止朗读（与 Web 一致）
        readAloud.stop()
        beginStream(updated, user, assistant, apiKey, systemPrompt = buildSystemPrompt(updated, includeMemory = _state.value.settings.contextManagerEnabled))
    }

    fun stop() {
        // 停止生成同时停止朗读（与 Web 一致）
        readAloud.stop()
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
            startedAt = System.currentTimeMillis(),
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
        beginStream(updated, user, assistant, apiKey, systemPrompt = buildSystemPrompt(updated, includeMemory = _state.value.settings.contextManagerEnabled))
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
            startedAt = System.currentTimeMillis(),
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
            systemPrompt = buildSystemPrompt(updated, includeMemory = _state.value.settings.contextManagerEnabled),
            prefix = prefix,
        )
    }

    fun switchVersion(messageId: String) {
        if (_state.value.streaming) return
        val session = _state.value.active ?: return
        val target = session.messages.firstOrNull { it.id == messageId }
        // 用户消息分支：切到该提问当前选中的回答（没有则取最后一条回答），显示完整问答
        val resolved = if (target?.role == "user") {
            target.selectedChildId
                ?: session.messages.lastOrNull { it.parentId == target.id }?.id
                ?: target.id
        } else {
            messageId
        }
        val updated = session.withCurrent(resolved)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated)
    }

    /**
     * 编辑提问：在原问题同一父节点下新增同父版本（原问答作为兄弟分支保留，可切换），
     * 并立即流式重新生成 —— 对齐 Web `editMessage` 与官方行为。
     */
    private fun sendEdited(session: LocalSession, originalId: String, text: String, apiKey: String) {
        clearEditingState()
        val visible = session.visibleMessages()
        val index = visible.indexOfFirst { it.id == originalId }
        val original = visible.getOrNull(index)
        if (original == null || original.role != "user") {
            notify("原消息不存在，已取消修改")
            return
        }
        if (text.isEmpty() && original.files.isEmpty()) {
            notify("请输入内容")
            return
        }
        val current = _state.value
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val thinking = profile.thinkingEnabled(current.settings.thinking)
        val search = current.settings.search && profile.tools.supportsSearch && !current.settings.minorMode
        val now = System.currentTimeMillis()
        val parentId = original.parentId
        val user = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = parentId,
            role = "user",
            createdAt = now,
            content = text,
            files = original.files,
            latestReminder = buildLatestReminder(current.settings.location, current.settings.locale, client.timeZone()),
        )
        // 发送前预检（§B6）：修改提问会丢弃其后的历史，但之前的部分仍全量发送
        if (!current.settings.contextManagerEnabled) {
            val estimated = estimateRequestTokens(
                buildSystemPrompt(session, includeMemory = false),
                visible.take(index) + user,
            )
            if (estimated > HARD_CONTEXT_WINDOW) {
                notify("输入约 ${estimated / 1000}K tokens，超过服务端 1M 窗口；请开启「上下文与记忆」或减少历史后再发送")
                return
            }
        }
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = now,
            startedAt = now,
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
        val updated = session.copy(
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
            editing = false,
            sessions = summaries(),
            notice = "已重新生成",
        )
        streamSessionId = updated.id
        streamMessageId = assistant.id
        readAloud.stop()
        beginStream(updated, user, assistant, apiKey, systemPrompt = buildSystemPrompt(updated, includeMemory = _state.value.settings.contextManagerEnabled))
    }

    private fun beginStream(
        session: LocalSession,
        question: LocalMessage,
        assistant: LocalMessage,
        apiKey: String,
        systemPrompt: String,
        prefix: LocalMessage? = null,
        systemSuffix: String? = null,
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val profile = resolveSessionProfile(session.modeId, session.createModel)
            val history = session.visibleMessages()
                .takeWhile { it.id != question.id }
            val contextBudget = resolveContextBudget(_state.value.settings.contextBudget, session.modeId)
            val contextEnabled = _state.value.settings.contextManagerEnabled
            val rounds = if (contextEnabled) {
                analyzeSessionContext(
                    session,
                    contextBudget,
                    true,
                    limitsOverride = budgetLimitsOverride(
                        _state.value.settings.contextBudget,
                        _state.value.settings.contextBudgetCustomK,
                    ),
                ).plan.rounds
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
                supportsLatestReminder = profile.model == ChatModel.Flash,
            )
            val tools = when (profile.tools) {
                ToolMode.UrlAndSearch -> buildList {
                    add("deepseek_read_url")
                    if (assistant.search) add("deepseek_web_search")
                }
                ToolMode.Url -> listOf("deepseek_read_url")
                // pro：标准服务端搜索工具单独声明，见 webSearchMaxUses
                ToolMode.StandardWebSearch, ToolMode.None -> emptyList()
            }
            val isFirstRound = history.none { it.role == "assistant" }
            // 服务端限制：标准 web_search 不能与 safety_check / title 同请求
            // （"other tools cannot be used together with ... `safety_check` or `title` yet"）
            val proWebSearch = profile.tools == ToolMode.StandardWebSearch && assistant.search
            val request = buildMessageRequest(
                model = profile.model,
                system = systemWithFeedbackHints(
                    session.id,
                    systemSuffix?.let { suffix ->
                        if (systemPrompt.isBlank()) suffix else "$systemPrompt\n\n$suffix"
                    } ?: systemPrompt,
                ),
                messages = messages,
                thinking = assistant.thinking,
                effort = if (assistant.thinking) profile.effort else null,
                maxTokens = profile.maxTokens,
                temperature = if (!assistant.thinking) {
                    // 创作温度统一在「个性化」里设置（0.85–1.00），所有创作会话共用
                    if (session.modeId == "create") settings.createTemperature else null
                } else null,
                tools = tools,
                safetyCheck = profile.safetyCheck && !proWebSearch,
                title = profile.sameStreamTitle && !proWebSearch && isFirstRound && session.title.isBlank(),
                webSearchMaxUses = if (proWebSearch) PRO_WEB_SEARCH_MAX_USES else null,
            )
            val hasFiles = messages.any { message ->
                (message["content"] as? kotlinx.serialization.json.JsonArray)
                    ?.any { block -> (block as? kotlinx.serialization.json.JsonObject)?.str("type") in setOf("image", "document") } == true
            }
            val accumulator = ReplyAccumulator()
            var streamTitle: String? = null
            var lastUiUpdate = 0L
            var finalBlocks: List<kotlinx.serialization.json.JsonObject> = emptyList()
            var finalUsage: LocalUsage? = null
            var finalStop: String? = null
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
                finalBlocks = accumulator.finish("done", System.currentTimeMillis())
                finalUsage = accumulator.usage
                finalStop = accumulator.stopReason
                // E1：创作模式被 max_tokens 截断时自动续写（assistant 前缀，追加到同一条回答，≤5 段）
                var segments = 0
                while (
                    session.modeId == "create" &&
                    finalStop == "max_tokens" &&
                    segments < MAX_AUTO_CONTINUE_SEGMENTS
                ) {
                    segments++
                    val round = ReplyAccumulator()
                    val contMessages = toRequestMessages(
                        history = history,
                        question = question,
                        prefix = assistant.copy(blocks = finalBlocks, prefix = true),
                        thinking = assistant.thinking,
                        includeImages = modelSupportsVision(profile.model),
                        rounds = rounds,
                        supportsLatestReminder = false,
                    )
                    val contRequest = buildMessageRequest(
                        model = profile.model,
                        system = systemWithFeedbackHints(
                            session.id,
                            systemSuffix?.let { suffix ->
                                if (systemPrompt.isBlank()) suffix else "$systemPrompt\n\n$suffix"
                            } ?: systemPrompt,
                        ),
                        messages = contMessages,
                        thinking = assistant.thinking,
                        effort = null,
                        maxTokens = profile.maxTokens,
                        temperature = if (!assistant.thinking) settings.createTemperature else null,
                        tools = emptyList(),
                        safetyCheck = false,
                        title = false,
                    )
                    client.streamMessage(apiKey, contRequest, false).collect { event ->
                        round.apply(event, System.currentTimeMillis())
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate >= 40 || event.type == "message_stop") {
                            lastUiUpdate = now
                            applyAssistantBlocks(
                                session.id,
                                assistant.id,
                                finalBlocks + round.blockList(),
                                mergeUsage(finalUsage, round.usage),
                                "streaming",
                                streamTitle,
                            )
                        }
                    }
                    finalBlocks = finalBlocks + round.finish("done", System.currentTimeMillis())
                    finalUsage = mergeUsage(finalUsage, round.usage)
                    finalStop = round.stopReason
                }
                finishAssistant(
                    sessionId = session.id,
                    messageId = assistant.id,
                    blocks = finalBlocks,
                    usage = finalUsage,
                    status = "done",
                    stopReason = finalStop,
                    streamTitle = streamTitle,
                )
            } catch (cancel: CancellationException) {
                withContext(NonCancellable) {
                    finishAssistant(
                        sessionId = session.id,
                        messageId = assistant.id,
                        blocks = finalBlocks.ifEmpty {
                            accumulator.finish("stopped", System.currentTimeMillis())
                        },
                        usage = finalUsage ?: accumulator.usage,
                        status = "stopped",
                        stopReason = finalStop ?: accumulator.stopReason,
                        streamTitle = streamTitle,
                    )
                }
                throw cancel
            } catch (error: Throwable) {
                val message = error.message?.takeIf { it.isNotBlank() } ?: "请求失败"
                val blocks = finalBlocks.ifEmpty {
                    accumulator.finish("error", System.currentTimeMillis())
                }.toMutableList()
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
                    usage = finalUsage ?: accumulator.usage,
                    status = "error",
                    stopReason = finalStop ?: accumulator.stopReason,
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

    /** 自动续写：两段流式用量相加（输入/缓存/输出/搜索次数）。 */
private fun mergeUsage(a: LocalUsage?, b: LocalUsage?): LocalUsage? {
    if (a == null) return b
    if (b == null) return a
    return LocalUsage(
        inputTokens = a.inputTokens + b.inputTokens,
        cacheCreationInputTokens = a.cacheCreationInputTokens + b.cacheCreationInputTokens,
        cacheReadInputTokens = a.cacheReadInputTokens + b.cacheReadInputTokens,
        outputTokens = a.outputTokens + b.outputTokens,
        webSearchRequests = a.webSearchRequests + b.webSearchRequests,
    )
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
        // 流式期间不刷新会话摘要：repository.list() 会遍历/解析全部会话 JSON，
        // 40ms 一次会把主线程拖到掉帧（抽屉标题只在结束时更新一次即可）。
        _state.value = _state.value.copy(active = updated)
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
        // 落盘前先把流式引用位置记号换成正式 [citation:N]（会话/ZIP/分享里不留记号）
        val settledBlocks = normalizeCitationMarks(blocks)
        val active = _state.value.active
        val base = if (active?.id == sessionId) active else repository.load(sessionId) ?: return
        val finishedAt = System.currentTimeMillis()
        val messages = base.messages.map { message ->
            if (message.id == messageId) {
                message.copy(
                    status = status,
                    blocks = settledBlocks,
                    usage = usage ?: message.usage,
                    stopReason = stopReason,
                    error = error,
                    prefix = error == null,
                    finishedAt = finishedAt,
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
        maybeAutoRead(sessionId, messageId, blocks, status)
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
                val now = System.currentTimeMillis()
                val updated = latest.copy(
                    memory = memory,
                    updatedAt = now,
                    memoryUpdatedAt = now,
                    memoryUpdatedRounds = getContextRounds(latest.visibleMessages()).size,
                )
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
            resolveContextBudget(current.contextBudget, session.modeId),
            true,
            limitsOverride = budgetLimitsOverride(current.contextBudget, current.contextBudgetCustomK),
        )
        if (!usage.shouldCompact) return
        // 冷却与轮次间隔（§10.1/§25.3）：5 分钟内或不足 8 轮不重复整理；对话太短（<3 轮）也不值得。
        if (memoryCooldownState(session).blocked) return
        if (usage.plan.totalRounds < 3) return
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
                    val now = System.currentTimeMillis()
                    repository.save(
                        latest.copy(
                            memory = memory,
                            updatedAt = now,
                            memoryUpdatedAt = now,
                            memoryUpdatedRounds = getContextRounds(latest.visibleMessages()).size,
                        )
                    )
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 设置
    // -----------------------------------------------------------------------

    fun setApiKey(value: String) {
        settings.setApiKey(value)
        // 首启填完 Key 即完成引导：直接进欢迎页，不再插入一次性引导页
        if (settings.hasApiKey()) settings.onboarded = true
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

    fun setFontSizeLevel(value: Int) {
        settings.fontSizeLevel = value
        refreshSettings()
    }

    fun setFontSizeFollowSystem(value: Boolean) {
        // 关闭跟随：冻结当前滑杆位置 = 系统映射档位，不调回标准（官方 tj 提交语义，文字不跳变）
        if (!value && settings.fontSizeFollowSystem) {
            settings.fontSizeLevel = SettingsStore.systemFontLevel(
                getApplication<Application>().resources.configuration.fontScale
            )
        }
        settings.fontSizeFollowSystem = value
        refreshSettings()
    }

    fun setTtsVoice(value: String) {
        settings.ttsVoice = value
        readAloud.updateVoice(value)
        refreshSettings()
    }

    fun setAutoReadAloud(value: Boolean) {
        settings.autoReadAloud = value
        // 关闭开关 = 立即停止正在进行的朗读（对齐 Web MobileHeader）
        if (!value) readAloud.stop()
        refreshSettings()
    }

    fun setUserName(value: String) {
        settings.userName = value
        refreshSettings()
    }

    /** 裁剪后的头像位图：每次用唯一文件名保存（Coil 对同路径文件会命中旧缓存）。 */
    fun setAvatarBitmap(bitmap: android.graphics.Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = getApplication<Application>().filesDir
            val file = java.io.File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            runCatching {
                java.io.FileOutputStream(file).use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
            }.onSuccess {
                settings.avatarPath?.takeIf { it != file.absolutePath }?.let { old ->
                    runCatching { java.io.File(old).delete() }
                }
                settings.avatarPath = file.absolutePath
                refreshSettings()
            }.onFailure { notify("头像保存失败，请重试") }
        }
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

    fun setOnboarded(value: Boolean) {
        settings.onboarded = value
        refreshSettings()
    }

    fun setHaptics(value: Boolean) {
        settings.haptics = value
        refreshSettings()
    }

    fun setMinorMode(value: Boolean, year: Int = 0, month: Int = 0) {
        settings.minorMode = value
        if (year in 1900..2100) {
            settings.birthYear = year
            settings.birthMonth = month.coerceIn(1, 12)
        }
        refreshSettings()
    }

    fun setContextBudgetCustomK(k: Int) {
        settings.contextBudgetCustomK = k
        settings.contextBudget = BUDGET_CUSTOM
        refreshSettings()
    }

    fun setContextBudget(id: ContextBudgetId) {
        settings.contextBudget = id.wire
        refreshSettings()
    }

    /** 预算回到「跟随模式」（极速 64K、专家/创作 128K）。 */
    fun followContextBudget() {
        settings.contextBudget = BUDGET_FOLLOW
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
        onboarded = settings.onboarded,
        locale = settings.locale,
        theme = settings.theme,
        ttsVoice = settings.ttsVoice,
        autoReadAloud = settings.autoReadAloud,
        thinking = settings.thinking,
        search = settings.search,
        userName = settings.userName,
        avatarPath = settings.avatarPath,
        thinkingAutoCollapse = settings.thinkingAutoCollapse,
        fontSizeLevel = settings.fontSizeLevel,
        fontSizeFollowSystem = settings.fontSizeFollowSystem,
        defaultMode = settings.defaultMode,
        createModelTier = settings.createModelTier,
        showModeSelector = settings.showModeSelector,
        haptics = settings.haptics,
        minorMode = settings.minorMode,
        birthYear = settings.birthYear,
        birthMonth = settings.birthMonth,
        contextBudget = settings.contextBudget,
        contextBudgetCustomK = settings.contextBudgetCustomK,
        contextManagerEnabled = settings.contextManagerEnabled,
        autoMemory = settings.autoMemory,
        location = settings.location,
        createTemperature = settings.createTemperature,
    )

    private fun verifyKey() {
        val apiKey = settings.apiKey() ?: return
        viewModelScope.launch {
            runCatching { client.verifyKey(apiKey) }
                .onFailure { notify("API Key 无效，请检查后重试：${it.message}") }
        }
    }

    fun loadBalance(refresh: Boolean = false, onResult: ((Boolean) -> Unit)? = null) {
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            _state.value = _state.value.copy(balance = BalanceState(error = "填入 API Key 后可查询余额"))
            onResult?.invoke(false)
            return
        }
        // 缓存先显示：退出重进不丢余额；刷新时才转圈
        val cached = settings.balanceCache
        if (cached != null) {
            runCatching {
                val j = org.json.JSONObject(cached)
                val arr = j.optJSONArray("balances") ?: org.json.JSONArray()
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    io.github.citynanflower.deepseekchat.api.BalanceInfo(
                        o.optString("currency"), o.optString("total_balance"),
                        o.optString("granted_balance"), o.optString("topped_up_balance"),
                    )
                }
                _state.value = _state.value.copy(
                    balance = BalanceState(loading = false, available = j.optBoolean("available", true), balances = list)
                )
            }
        }
        if (refresh || cached == null) {
            _state.value = _state.value.copy(balance = _state.value.balance.copy(loading = true, error = null))
        }
        viewModelScope.launch {
            runCatching { client.fetchBalance(apiKey) }
                .onSuccess { result ->
                    settings.balanceCache = org.json.JSONObject()
                        .put("available", result.available)
                        .put("balances", org.json.JSONArray().apply {
                            result.balances.forEach {
                                put(
                                    org.json.JSONObject()
                                        .put("currency", it.currency)
                                        .put("total_balance", it.totalBalance)
                                        .put("granted_balance", it.grantedBalance)
                                        .put("topped_up_balance", it.toppedUpBalance)
                                )
                            }
                        }).toString()
                    _state.value = _state.value.copy(
                        balance = BalanceState(
                            loading = false,
                            available = result.available,
                            balances = result.balances,
                        )
                    )
                    onResult?.invoke(true)
                }
                .onFailure { error ->
                    if (settings.balanceCache == null) {
                        _state.value = _state.value.copy(
                            balance = BalanceState(loading = false, error = userMessageForError(error.message))
                        )
                    } else {
                        _state.value = _state.value.copy(balance = _state.value.balance.copy(loading = false))
                    }
                    onResult?.invoke(false)
                }
        }
    }

    // -----------------------------------------------------------------------
    // 导入 / 导出
    // -----------------------------------------------------------------------

    fun exportArchive(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val export = repository.buildExportBundle()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    PortableArchive.write(export.bundle, out, export.imageFiles)
                } ?: error("无法写入文件")
            }.onSuccess {
                notify("已导出全部会话（Portable v3，含图片）")
            }.onFailure {
                notify("导出失败：${it.message}")
            }
        }
    }

    fun exportSessions(ids: List<String>, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val export = repository.buildExportBundle(ids)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    PortableArchive.write(export.bundle, out, export.imageFiles)
                } ?: error("无法写入文件")
            }.onSuccess {
                notify("已导出 ${ids.size} 个会话（Portable v3，含图片）")
            }.onFailure {
                notify("导出失败：${it.message}")
            }
        }
    }

    fun exportSession(id: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val export = repository.buildExportBundle(listOf(id))
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    PortableArchive.write(export.bundle, out, export.imageFiles)
                } ?: error("无法写入文件")
            }.onSuccess {
                notify("已导出 1 个会话（Portable v3，含图片）")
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
    // 回答反馈（喜欢 / 不喜欢）
    // -----------------------------------------------------------------------

    fun messageFeedback(messageId: String): String? = settings.messageFeedback(messageId)

    // -----------------------------------------------------------------------
    // 分享记录（我分享过的对话）
    // -----------------------------------------------------------------------

    fun sharedRecords(): List<SharedRecord> = settings.sharedRecords()

    fun recordShare(sessionId: String?, title: String, format: String, groups: Int, anchorMessageId: String? = null) {
        val id = sessionId ?: return
        if (id.isBlank() || groups <= 0) return
        settings.recordShare(
            SharedRecord(
                sessionId = id,
                title = title,
                sharedAt = System.currentTimeMillis(),
                format = format,
                groups = groups,
                anchorMessageId = anchorMessageId,
            ),
        )
    }

    fun deleteSharedRecord(sessionId: String) {
        settings.deleteSharedRecord(sessionId)
    }

    /**
     * 记录回答反馈：只落本机。
     * - like：仅记录状态（下次进入仍显示已喜欢）；
     * - dislike：记录原因，并把「改进项」注入当前会话后续请求的 system（回答会真正受影响）。
     */
    fun recordFeedback(messageId: String, value: String?, note: String? = null) {
        settings.setMessageFeedback(messageId, value, note)
        if (value == "dislike" && !note.isNullOrBlank()) {
            val sessionId = _state.value.active?.id
            if (!sessionId.isNullOrBlank()) settings.addFeedbackHint(sessionId, note)
        }
        notify(
            when (value) {
                "like" -> "已记录：喜欢"
                "dislike" -> "已记录：不喜欢，后续回答会参考"
                else -> "已取消反馈"
            },
        )
    }

    /** 把用户「不喜欢」的改进项拼到 system 末尾（仅当前会话，实际生效）。 */
    private fun systemWithFeedbackHints(sessionId: String, prompt: String): String {
        val hints = settings.feedbackHints(sessionId)
        if (hints.isEmpty()) return prompt
        return prompt + "\n\n用户在以往回答中明确表达过以下不满，请在后续回答中避免同类问题：\n" +
            hints.joinToString("\n") { "- $it" }
    }

    // -----------------------------------------------------------------------
    // 语音输入（按住说话：松手转写并直接发送，对齐 Web ChatInput.tsx）
    // -----------------------------------------------------------------------

    /**
     * 开始录音（权限已由 UI 层确认）。
     * 返回 false 表示被拦下（无 Key / 正在生成 / 正在导入 / 已在录音）。
     */
    fun startVoiceInput(): Boolean {
        val current = _voiceInput.value
        if (current.status != VoiceInputStatus.Idle) return true // 已经录着
        if (_state.value.importing) return false
        if (_state.value.streaming) {
            notify("正在生成回复，请稍候再试")
            return false
        }
        if (settings.apiKey().isNullOrBlank()) {
            notify("请先在设置中填写 API Key")
            return false
        }
        voiceHoldMode = true
        voiceOperation += 1
        val operation = voiceOperation
        _voiceInput.value = VoiceInputState(status = VoiceInputStatus.Recording, seconds = 0)
        performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Select)
        try {
            voiceRecorder = io.github.citynanflower.deepseekchat.voice.VoiceRecorder.start {
                if (voiceOperation == operation) {
                    notify("已达到单次录音时长上限")
                    stopVoiceInput(cancelled = false)
                }
            }
        } catch (_: SecurityException) {
            _voiceInput.value = VoiceInputState()
            performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Error)
            notify("无法使用麦克风，请在系统设置中允许访问")
            return false
        } catch (_: Throwable) {
            _voiceInput.value = VoiceInputState()
            performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Error)
            notify("语音识别失败，请稍后再试")
            return false
        }
        voiceStartedAt = System.currentTimeMillis()
        // 半秒刷新一次，让显示的秒数与实际录音时长保持一致
        voiceSecondsJob = viewModelScope.launch {
            while (_voiceInput.value.recording) {
                _voiceInput.value = _voiceInput.value.copy(
                    seconds = ((System.currentTimeMillis() - voiceStartedAt) / 1000).toInt(),
                )
                kotlinx.coroutines.delay(500)
            }
        }
        return true
    }

    /** 录音中更新上滑取消状态 */
    fun setVoiceArmed(armed: Boolean) {
        _voiceInput.value = _voiceInput.value.copy(armed = armed)
    }

    /** 供遮罩上的声纹条每帧读取最新电平（录音器不在时返回静默柱） */
    fun voiceSpectrumLevels(): FloatArray {
        val analyser = voiceRecorder?.analyser ?: return FloatArray(60)
        return analyser.currentLevels()
    }

    /**
     * 结束录音：cancelled=true 丢弃；否则转写并按来源处理
     * （按住说话 = 直接发送；普通点击 = 插入输入框）。
     */
    fun stopVoiceInput(cancelled: Boolean) {
        val recorder = voiceRecorder
        voiceSecondsJob?.cancel()
        voiceSecondsJob = null
        if (recorder == null) {
            _voiceInput.value = VoiceInputState()
            return
        }
        voiceRecorder = null
        val operation = voiceOperation
        if (cancelled) {
            _voiceInput.value = VoiceInputState()
            recorder.cancel()
            voiceHoldMode = false
            return
        }
        _voiceInput.value = VoiceInputState(status = VoiceInputStatus.Transcribing)
        val holdMode = voiceHoldMode
        voiceHoldMode = false
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val audio = recorder.stop()
                if (voiceOperation != operation || audio == null) return@launch
                val apiKey = settings.apiKey()
                if (apiKey.isNullOrBlank()) {
                    _voiceInput.value = VoiceInputState()
                    return@launch
                }
                val text = client.transcribe(apiKey, audio)
                if (voiceOperation != operation) return@launch
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    if (text.isNotBlank()) {
                        performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Success)
                        if (holdMode) {
                            setInput(text.trim())
                            send()
                        } else {
                            val existing = _state.value.input
                            setInput(if (existing.isBlank()) text.trim() else "$existing $text".trim())
                        }
                    } else {
                        performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Warning)
                        notify("未识别到语音内容")
                    }
                    _voiceInput.value = VoiceInputState()
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                _voiceInput.value = VoiceInputState()
            } catch (_: Throwable) {
                if (voiceOperation == operation) {
                    performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Error)
                    notify("语音识别失败，请稍后再试")
                    _voiceInput.value = VoiceInputState()
                }
            }
        }
    }

    /** 按住说话时长过短（<300ms）：取消并提示 */
    fun holdTooShort() {
        voiceHoldMode = false
        stopVoiceInput(cancelled = true)
        notify("按住说话，松开发送")
    }

    private fun performHaptic(pattern: io.github.citynanflower.deepseekchat.voice.HapticPattern) {
        io.github.citynanflower.deepseekchat.voice.DsHaptics.perform(
            getApplication(),
            pattern,
            _state.value.settings.haptics,
        )
    }

    // -----------------------------------------------------------------------
    // 朗读（TTS）
    // -----------------------------------------------------------------------

    fun toggleReadAloud(messageId: String, text: String) {
        val apiKey = settings.apiKey()
        if (apiKey.isNullOrBlank()) {
            notify("请先在设置中填写 API Key")
            return
        }
        performHaptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap)
        readAloud.toggle(apiKey, messageId, text) { message -> notify(message) }
    }

    fun stopReadAloud() {
        readAloud.stop()
    }

    /** 自动朗读：流式结束后朗读该会话最新一条完成回复（只读新生成的，不读历史） */
    private fun maybeAutoRead(sessionId: String, messageId: String, blocks: List<kotlinx.serialization.json.JsonObject>, status: String) {
        if (status != "done") return
        // 未成年人模式：关闭自动朗读（手动朗读仍可用）
        if (_state.value.settings.minorMode) return
        if (!_state.value.settings.autoReadAloud) return
        if (messageId == lastAutoReadId) return
        val text = io.github.citynanflower.deepseekchat.chat.getReplyText(blocks)
        if (text.isBlank()) return
        val apiKey = settings.apiKey() ?: return
        lastAutoReadId = messageId
        readAloud.start(apiKey, messageId, text) { message -> notify(message) }
    }

    // -----------------------------------------------------------------------
    // 实时语音通话
    // -----------------------------------------------------------------------

    fun openVoiceCall(): Boolean =
        if (_state.value.settings.minorMode) false else voiceCall.open()

    fun closeVoiceCall() = voiceCall.close()

    fun toggleVoiceCallMic() = voiceCall.toggleMic()

    fun setVoiceCallVoice(voice: String) = voiceCall.setVoice(voice)

    fun setVoiceCallSearch(enabled: Boolean) = voiceCall.setSearch(enabled)

    fun setVoiceCallScenario(scenario: io.github.citynanflower.deepseekchat.voice.VoiceScenario) =
        voiceCall.setScenario(scenario)

    fun toggleVoiceCallTextMode() = voiceCall.toggleTextMode()

    /**
     * 语音通话轮次：与 send() 同链路，但覆写思考/搜索并附加情景尾注。
     * 返回会话 id；失败（正在生成/无 Key）返回 null。
     */
    fun sendVoiceTurn(
        text: String,
        overrides: VoiceTurnOverrides,
    ): String? {
        val current = _state.value
        if (current.streaming || current.importing) return null
        if (text.isBlank()) return null
        val apiKey = settings.apiKey() ?: return null
        val session = current.active ?: createSessionFromWelcome()
        val profile = resolveSessionProfile(session.modeId, session.createModel)
        val now = System.currentTimeMillis()
        val parentId = session.visibleMessages().lastOrNull()?.id
        val user = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = parentId,
            role = "user",
            createdAt = now,
            content = text,
            latestReminder = buildLatestReminder(
                _state.value.settings.location,
                _state.value.settings.locale,
                client.timeZone(),
            ),
        )
        val assistant = LocalMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            role = "assistant",
            createdAt = now,
            startedAt = now,
            model = profile.model.wire,
            thinking = overrides.thinking,
            search = overrides.search,
            prefix = true,
            status = "streaming",
            blocks = emptyList(),
        )
        var messages = session.messages.map { message ->
            if (message.id == parentId) message.copy(selectedChildId = user.id) else message
        }
        messages = messages + user + assistant
        val title = session.title.takeIf { it.isNotBlank() } ?: text.replace('\n', ' ').take(24)
        val updated = session.copy(
            title = title,
            updatedAt = now,
            messages = messages,
            rootMessageId = session.rootMessageId ?: user.id,
        ).withCurrent(assistant.id)
        repository.save(updated)
        _state.value = _state.value.copy(active = updated, streaming = true, sessions = summaries())
        beginStream(
            updated,
            user,
            assistant,
            apiKey,
            systemPrompt = buildSystemPrompt(updated, includeMemory = _state.value.settings.contextManagerEnabled),
            systemSuffix = overrides.systemSuffix,
        )
        return updated.id
    }

    fun importArchive(uri: Uri) {
        // 导入期间取消进行中的语音（对齐 Web：importingHistory 开始即 cancelVoice）
        if (_voiceInput.value.status != VoiceInputStatus.Idle) {
            stopVoiceInput(cancelled = true)
        }
        voiceCall.close()
        _state.value = _state.value.copy(importing = true)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val tmp = java.io.File(getApplication<Application>().cacheDir, "import_tmp.zip")
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > 1024L * 1024 * 1024) error("归档超过 1024MB 上限")
                            out.write(buf, 0, n)
                        }
                    }
                } ?: error("无法读取文件")
                val bundle = PortableArchive.readZip(tmp, streamImages = true)
                val importedCount = repository.mergeAll(bundle, tmp)
                tmp.delete()
                importedCount
            }.onSuccess { importedCount ->
                // 合并导入：保留本机现有会话、当前打开的对话与输入草稿
                _state.value = _state.value.copy(
                    importing = false,
                    sessions = summaries(),
                    notice = if (importedCount > 0) {
                        "已导入 $importedCount 个会话"
                    } else {
                        "没有新增会话"
                    },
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
            temperature = if (mode == ModeId.Create) settings.createTemperature else null,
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

    override fun onCleared() {
        voiceCall.release()
        super.onCleared()
    }
}
