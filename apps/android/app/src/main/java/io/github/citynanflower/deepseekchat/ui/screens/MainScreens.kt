package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.components.AttachPanel
import io.github.citynanflower.deepseekchat.ui.components.Composer
import io.github.citynanflower.deepseekchat.ui.components.MessageItem
import io.github.citynanflower.deepseekchat.ui.components.WhaleMark
import io.github.citynanflower.deepseekchat.ui.components.ModeCapsule
import java.time.LocalTime
import kotlin.random.Random

private val greetingHello = listOf(
    "你好，让我们开始聊天吧",
    "你好，有什么我能帮你的吗？",
    "你好，我能帮什么忙吗？",
    "嗨！今天想聊些什么？",
)
private val greetingWelcomeBack = listOf("欢迎回来，随时开始吧", "欢迎回来，想从哪里开始？")
private val greetingLateNight = listOf("深夜好，还在忙吗？", "夜深了，注意休息，也随时聊聊")

/** 与 Web greeting.ts 同池：深夜专属，其余时段问候 + 通用问候，有历史会话加欢迎回来 */
private fun pickGreeting(hasHistory: Boolean): String {
    val hour = LocalTime.now().hour
    val pool = if (hour >= 23 || hour < 5) {
        greetingLateNight
    } else {
        buildList {
            add(
                when {
                    hour < 12 -> "早上好，我能帮什么忙吗？"
                    hour < 18 -> "下午好，我能帮什么忙吗？"
                    else -> "晚上好，我能帮什么忙吗？"
                },
            )
            addAll(greetingHello)
            if (hasHistory) addAll(greetingWelcomeBack)
        }
    }
    return pool[Random.nextInt(pool.size)]
}

@Composable
fun WelcomeScreen(
    state: ChatUiState,
    placeholder: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onVoiceHoldStart: () -> Unit,
    onVoiceHoldEnd: (Boolean) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onMode: (ModeId) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onPreset: () -> Unit,
    onGenre: () -> Unit,
    onTemperature: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val greeting = remember { pickGreeting(state.sessions.isNotEmpty()) }
    val mode = if (state.settings.showModeSelector) state.welcomeMode else ModeId.from(state.settings.defaultMode)
    val profile = resolveSessionProfile(
        mode.wire,
        if (mode == ModeId.Create) {
            if (state.welcomeCreateTier == CreateTier.Pro) "deepseek-v4-pro" else "deepseek-flash"
        } else null,
    )
    var attachOpen by remember { mutableStateOf(false) }
    var holdBar by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WhaleMark(size = DsTokens.whaleSizeMobile.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (state.settings.showModeSelector) {
                Spacer(Modifier.height(26.dp))
                ModeCapsule(selected = state.welcomeMode, onSelect = onMode)
            }
        }
        Spacer(Modifier.weight(1f))
        Composer(
            home = true,
            holdBar = holdBar,
            recording = false,
            attachOpen = attachOpen,
            onVoice = { holdBar = true },
            onKeyboard = { holdBar = false },
            onHoldStart = onVoiceHoldStart,
            onHoldEnd = onVoiceHoldEnd,
            onAttach = {
                attachOpen = !attachOpen
                onAttach()
            },
            attachPanel = { AttachPanel(onCamera = onCamera, onGallery = onGallery, onFiles = onFiles) },
            input = state.input,
            placeholder = placeholder,
            attachments = state.attachments,
            modeId = mode,
            createTier = state.welcomeCreateTier,
            thinking = state.settings.thinking,
            search = state.settings.search,
            streaming = state.streaming,
            enabled = !state.importing,
            allowImages = modelSupportsVision(profile.model),
            presetName = state.welcomePreset?.name,
            genreLabel = genreLabel(state.welcomeGenreId),
            temperature = state.welcomeTemperature,
            context = null,
            onInput = onInput,
            onSend = onSend,
            onStop = onStop,
            onRemoveAttachment = onRemoveAttachment,
            onThinking = onThinking,
            onSearch = onSearch,
            onCreateTier = onCreateTier,
            onPreset = onPreset,
            onGenre = onGenre,
            onTemperature = onTemperature,
            onContext = {},
        )
    }
}

@Composable
fun ChatScreen(
    state: ChatUiState,
    session: LocalSession,
    placeholder: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onVoiceHoldStart: () -> Unit,
    onVoiceHoldEnd: (Boolean) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onPreset: () -> Unit,
    onGenre: () -> Unit,
    onTemperature: (Double) -> Unit,
    onContext: () -> Unit,
    onRegenerate: (String) -> Unit,
    onContinue: (String) -> Unit,
    onSwitchVersion: (String) -> Unit,
    onReadAloud: (LocalMessage) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var attachOpen by remember { mutableStateOf(false) }
    var holdBar by remember { mutableStateOf(false) }
    val messages = session.visibleMessages()
    val listState = rememberLazyListState()
    val nearBottom by remember { derivedStateOf { !listState.canScrollForward } }
    val lastMessage = messages.lastOrNull()
    LaunchedEffect(messages.size, lastMessage?.blocks?.size, lastMessage?.status) {
        if (messages.isNotEmpty() && nearBottom) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    val mode = ModeId.from(session.modeId)
    val profile = resolveSessionProfile(session.modeId, session.createModel)
    val budget = ContextBudgetId.from(state.settings.contextBudget)
    val contextUsage = if (state.settings.contextManagerEnabled) {
        remember(session, state.settings.contextBudget, state.settings.contextManagerEnabled) {
            analyzeSessionContext(session, budget, true)
        }
    } else null
    Column(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                MessageItem(
                    message = message,
                    session = session,
                    streaming = state.streaming && message.id == messages.lastOrNull()?.id,
                    contextEnabled = state.settings.contextManagerEnabled,
                    thinkingAutoCollapse = state.settings.thinkingAutoCollapse,
                    onRegenerate = onRegenerate,
                    onContinue = onContinue,
                    onSwitchVersion = onSwitchVersion,
                    onReadAloud = onReadAloud,
                    onShare = onShare,
                    onCitation = onCitation,
                )
            }
        }
        Composer(
            home = false,
            holdBar = holdBar,
            recording = false,
            attachOpen = attachOpen,
            onVoice = { holdBar = true },
            onKeyboard = { holdBar = false },
            onHoldStart = onVoiceHoldStart,
            onHoldEnd = onVoiceHoldEnd,
            onAttach = {
                attachOpen = !attachOpen
                onAttach()
            },
            attachPanel = { AttachPanel(onCamera = onCamera, onGallery = onGallery, onFiles = onFiles) },
            input = state.input,
            placeholder = placeholder,
            attachments = state.attachments,
            modeId = mode,
            createTier = if (session.createModel == "deepseek-v4-pro") CreateTier.Pro else CreateTier.Flash,
            thinking = state.settings.thinking,
            search = state.settings.search,
            streaming = state.streaming,
            enabled = !state.importing,
            allowImages = modelSupportsVision(profile.model),
            presetName = session.preset?.name,
            genreLabel = genreLabel(session.genreId),
            temperature = session.temperature ?: 1.0,
            context = contextUsage,
            onInput = onInput,
            onSend = onSend,
            onStop = onStop,
            onRemoveAttachment = onRemoveAttachment,
            onThinking = onThinking,
            onSearch = onSearch,
            onCreateTier = onCreateTier,
            onPreset = onPreset,
            onGenre = onGenre,
            onTemperature = onTemperature,
            onContext = onContext,
        )
    }
}

private fun genreLabel(id: String?): String =
    io.github.citynanflower.deepseekchat.chat.GENRES.firstOrNull { it.id == id }?.label ?: "自由"
