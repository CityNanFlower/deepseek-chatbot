@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.citynanflower.deepseekchat.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.citynanflower.deepseekchat.chat.GENRES
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.data.SettingsStore
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.DSTopBar
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.screens.ChatScreen
import io.github.citynanflower.deepseekchat.ui.screens.DrawerContent
import io.github.citynanflower.deepseekchat.ui.screens.HelpScreen
import io.github.citynanflower.deepseekchat.ui.screens.SettingsPage
import io.github.citynanflower.deepseekchat.ui.screens.SettingsScreen
import io.github.citynanflower.deepseekchat.ui.screens.WelcomeScreen
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity

@Composable
fun DeepSeekApp(state: ChatUiState, vm: ChatViewModel) {
    val dark = when (state.settings.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val fontScale = if (state.settings.fontSizeFollowSystem) {
        SettingsStore.STANDARD_FONT_SCALE
    } else {
        state.settings.fontSizeScale
    }
    DeepSeekTheme(darkTheme = dark, fontScale = fontScale) {
        AppContent(state, vm, dark)
    }
}

@Composable
private fun AppContent(state: ChatUiState, vm: ChatViewModel, dark: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalDeepSeekColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val configuration = LocalConfiguration.current
    val drawerWidth = minOf(360.dp, configuration.screenWidthDp.dp - 72.dp)
    val snackbar = remember { SnackbarHostState() }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsInitialPage by remember { mutableStateOf(SettingsPage.Root) }
    var helpOpen by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var mobileSearchOpen by remember { mutableStateOf(false) }
    var userMenuOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LocalSession?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalSession?>(null) }
    var presetOpen by remember { mutableStateOf(false) }
    var genreOpen by remember { mutableStateOf(false) }
    var shareTarget by remember { mutableStateOf<LocalSession?>(null) }
    var exportTarget by remember { mutableStateOf<LocalSession?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    val exportAllLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(vm::exportArchive) }
    val exportOneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = exportTarget
        if (uri != null && target != null) vm.exportSession(target.id, uri)
        exportTarget = null
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::importArchive) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) cameraUri?.let(vm::addAttachment)
        cameraUri = null
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(vm::addAttachment) }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::addAttachment) }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbar.showSnackbar(it)
            vm.consumeNotice()
        }
    }
    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
        mobileSearchOpen = false
        keyboard?.hide()
    }

    if (settingsOpen) {
        BackHandler { settingsOpen = false }
        SettingsScreen(
            state = state,
            vm = vm,
            onClose = { settingsOpen = false },
            onExport = { exportAllLauncher.launch("deepseek_chatbot_${timestamp()}.zip") },
            onImport = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            initialPage = settingsInitialPage,
        )
        return
    }
    if (helpOpen) {
        BackHandler { helpOpen = false }
        HelpScreen(onClose = { helpOpen = false })
        return
    }

    val allSessions = remember(state.sessions, state.active) {
        vm.allSessions().map { session ->
            if (session.id == state.active?.id) state.active ?: session else session
        }
    }
    val active = state.active
    val drawerProgress = remember { Animatable(if (drawerOpen) 1f else 0f) }
    LaunchedEffect(drawerOpen) {
        drawerProgress.animateTo(if (drawerOpen) 1f else 0f, tween(280))
    }
    val density = LocalDensity.current
    val pushPx = with(density) { drawerWidth.toPx() }
    val overlayColor = if (dark) Color.Black else Color.White
    val overlayAlpha = (if (dark) 0.45f else 0.5f) * drawerProgress.value
    val animatedDrawerWidth by animateDpAsState(
        targetValue = if (mobileSearchOpen) configuration.screenWidthDp.dp else drawerWidth,
        animationSpec = tween(280),
        label = "drawer-width",
    )
    val animatedDrawerPx = with(density) { animatedDrawerWidth.toPx() }
    val closeDrawer: () -> Unit = {
        drawerOpen = false
        mobileSearchOpen = false
        keyboard?.hide()
        Unit
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = pushPx * drawerProgress.value
                    scaleX = 1f - 0.04f * drawerProgress.value
                    scaleY = 1f - 0.04f * drawerProgress.value
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    clip = drawerProgress.value > 0.001f
                    shape = RoundedCornerShape((24f * drawerProgress.value).dp)
                    shadowElevation = with(density) { (40.dp * drawerProgress.value).toPx() }
                }
        ) {
        Scaffold(
            containerColor = colors.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                DSTopBar(
                    title = if (active == null) "" else active.title.ifBlank { "新对话" },
                    onMenu = {
                        keyboard?.hide()
                        drawerOpen = true
                    },
                    actions = {
                        DSIconButton(
                            icon = DsIcons.newChat,
                            contentDescription = "发起新会话",
                            onClick = { vm.newChat() },
                            size = 40.dp,
                            iconSize = 21.dp,
                            tint = colors.textPrimary,
                        )
                        if (active != null) {
                            DSIconButton(
                                icon = DsIcons.share,
                                contentDescription = "分享",
                                onClick = { shareTarget = active },
                                size = 40.dp,
                                iconSize = 19.dp,
                                tint = colors.textPrimary,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
            ) {
                if (active == null) {
                    WelcomeScreen(
                        state = state,
                        placeholder = placeholder(state),
                        onInput = vm::setInput,
                        onSend = vm::send,
                        onStop = vm::stop,
                        onAttach = {},
                        onCamera = {
                            val uri = createCameraUri(context)
                            cameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        onGallery = { galleryLauncher.launch("image/*") },
                        onFiles = { fileLauncher.launch(arrayOf("*/*")) },
                        onVoiceHoldStart = vm::startVoiceInput,
                        onVoiceHoldEnd = vm::stopVoiceInput,
                        onRemoveAttachment = vm::removeAttachment,
                        onThinking = vm::setThinking,
                        onSearch = vm::setSearch,
                        onMode = vm::setWelcomeMode,
                        onCreateTier = vm::setWelcomeCreateTier,
                        onPreset = { presetOpen = true },
                        onGenre = { genreOpen = true },
                        onTemperature = vm::setWelcomeTemperature,
                    )
                } else {
                    ChatScreen(
                        state = state,
                        session = active,
                        placeholder = placeholder(state),
                        onInput = vm::setInput,
                        onSend = vm::send,
                        onStop = vm::stop,
                        onAttach = {},
                        onCamera = {
                            val uri = createCameraUri(context)
                            cameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        onGallery = { galleryLauncher.launch("image/*") },
                        onFiles = { fileLauncher.launch(arrayOf("*/*")) },
                        onVoiceHoldStart = vm::startVoiceInput,
                        onVoiceHoldEnd = vm::stopVoiceInput,
                        onRemoveAttachment = vm::removeAttachment,
                        onThinking = vm::setThinking,
                        onSearch = vm::setSearch,
                        onCreateTier = vm::setSessionCreateTier,
                        onPreset = { presetOpen = true },
                        onGenre = { genreOpen = true },
                        onTemperature = vm::setSessionTemperature,
                        onContext = {
                            settingsInitialPage = SettingsPage.Context
                            settingsOpen = true
                        },
                        onRegenerate = vm::regenerate,
                        onContinue = vm::continueReply,
                        onSwitchVersion = vm::switchVersion,
                        onReadAloud = { message -> vm.showNotice("朗读功能准备中") },
                        onShare = { message -> shareTarget = active },
                        onCitation = {},
                    )
                }
            }
        }
            if (drawerProgress.value > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(overlayColor.copy(alpha = overlayAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = closeDrawer,
                        )
                )
            }
        }
        Box(
            Modifier
                .width(animatedDrawerWidth)
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -animatedDrawerPx * (1f - drawerProgress.value)
                    shadowElevation = with(density) { (24.dp * drawerProgress.value).toPx() }
                }
        ) {
            DrawerContent(
                state = state,
                allSessions = allSessions,
                searchOpen = mobileSearchOpen,
                onSearchOpenChange = { mobileSearchOpen = it },
                onNewChat = {
                    vm.newChat()
                    closeDrawer()
                },
                onOpen = { id ->
                    vm.openSession(id)
                    closeDrawer()
                },
                onRename = { renameTarget = it },
                onPin = { vm.togglePinned(it.id) },
                onDelete = { deleteTarget = it },
                onExport = {
                    exportTarget = it
                    exportOneLauncher.launch("deepseek_chatbot_${it.id.take(8)}.zip")
                },
                onUserMenu = {
                    mobileSearchOpen = false
                    userMenuOpen = true
                },
            )
        }
    }

    if (userMenuOpen) {
        ModalBottomSheet(onDismissRequest = { userMenuOpen = false }) {
            UserMenuSheet(
                userName = state.settings.userName.ifBlank { "用户" },
                avatarPath = state.settings.avatarPath,
                onSettings = {
                    userMenuOpen = false
                    settingsInitialPage = SettingsPage.Root
                    settingsOpen = true
                },
                onHelp = {
                    userMenuOpen = false
                    helpOpen = true
                },
            )
        }
    }
    if (presetOpen) {
        ModalBottomSheet(onDismissRequest = { presetOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    "选择预设",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                SheetRow("不预设", selected = (active?.preset ?: state.welcomePreset) == null) {
                    if (active != null) vm.setSessionPreset(null) else vm.setWelcomePreset(null)
                    presetOpen = false
                }
                state.presets.forEach { preset ->
                    SheetRow(
                        preset.name,
                        selected = (active?.preset?.id ?: state.welcomePreset?.id) == preset.id,
                    ) {
                        if (active != null) vm.setSessionPreset(preset) else vm.setWelcomePreset(preset)
                        presetOpen = false
                    }
                }
            }
        }
    }
    if (genreOpen) {
        ModalBottomSheet(onDismissRequest = { genreOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    "选择体裁",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                GENRES.forEach { genre ->
                    SheetRow(
                        genre.label,
                        selected = (active?.genreId ?: state.welcomeGenreId) == genre.id,
                    ) {
                        if (active != null) vm.setSessionGenre(genre.id) else vm.setWelcomeGenre(genre.id)
                        genreOpen = false
                    }
                }
            }
        }
    }
    renameTarget?.let { target ->
        var value by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名对话") },
            text = {
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.codeBackground)
                        .padding(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameSession(target.id, value)
                    renameTarget = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("永久删除对话") },
            text = { Text("删除后，该对话及其中上传的文件将不可恢复。确认删除吗？") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSession(target.id)
                    deleteTarget = null
                }) { Text("删除", color = colors.danger) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } },
        )
    }
    shareTarget?.let { target ->
        ModalBottomSheet(onDismissRequest = { shareTarget = null }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    "分享对话",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                AttachRow(DsIcons.share, "分享全文") {
                    shareText(context, target)
                    shareTarget = null
                }
                AttachRow(DsIcons.edit, "复制 Markdown") {
                    val text = buildMarkdown(target)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("DeepSeek ChatBot", text))
                    vm.showNotice("已复制 Markdown")
                    shareTarget = null
                }
            }
        }
    }
}

@Composable
private fun UserMenuSheet(
    userName: String,
    avatarPath: String?,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DSAvatar(avatarPath, userName, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(userName, style = MaterialTheme.typography.titleMedium)
        }
        AttachRow(DsIcons.settings, "系统设置", onSettings)
        AttachRow(DsIcons.info, "帮助与反馈", onHelp)
    }
}

@Composable
private fun AttachRow(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}

@Composable
private fun SheetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) colors.brand else colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text("已选", style = MaterialTheme.typography.labelSmall, color = colors.brand)
        }
    }
}

private fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun shareText(context: Context, session: LocalSession) {
    val text = buildMarkdown(session)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, session.title.ifBlank { "DeepSeek ChatBot" })
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "分享对话"))
}

private fun buildMarkdown(session: LocalSession): String {
    val builder = StringBuilder()
    builder.append("# ").append(session.title.ifBlank { "新对话" }).append("\n\n")
    session.visibleMessages().forEach { message ->
        if (message.role == "user") {
            builder.append("**用户：**\n\n").append(message.content).append("\n\n")
            message.files.forEach { builder.append("［附件：").append(it.name).append("］\n\n") }
        } else {
            val text = message.blocks.filter { it.str("type") == "text" }.joinToString("") {
                it.str("text").orEmpty()
            }
            if (text.isNotBlank()) {
                builder.append("**DeepSeek：**\n\n").append(text).append("\n\n")
            }
        }
    }
    return builder.toString().trim()
}

private fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())

private fun placeholder(state: ChatUiState): String {
    val tips = listOf(
        "给 DeepSeek 发送消息",
        "还有什么想聊的？",
        "换个角度问问看…",
        "把想法写下来，我们一起完善",
        "继续追问，或开启新话题",
        "准备好就继续吧",
    )
    val rounds = state.active?.messages?.count { it.role == "user" } ?: 0
    return if (rounds == 0) tips[0] else tips[(rounds % (tips.size - 1)) + 1]
}
