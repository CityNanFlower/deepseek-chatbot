@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.citynanflower.deepseekchat.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.GENRES
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DSCard
import io.github.citynanflower.deepseekchat.ui.components.DSDivider
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.DSRow
import io.github.citynanflower.deepseekchat.ui.components.DSSectionLabel
import io.github.citynanflower.deepseekchat.ui.components.SoftChip
import io.github.citynanflower.deepseekchat.ui.components.DSSwitch
import io.github.citynanflower.deepseekchat.ui.components.DsIcons

enum class SettingsPage { Root, Account, Data, FontSize, Personalize, Context, About, Presets }

@Composable
fun SettingsScreen(
    state: ChatUiState,
    vm: ChatViewModel,
    onClose: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    initialPage: SettingsPage = SettingsPage.Root,
) {
    var page by remember { mutableStateOf(initialPage) }
    val colors = LocalDeepSeekColors.current
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SettingsHeader(
            title = when (page) {
                SettingsPage.Root -> "系统设置"
                SettingsPage.Account -> "账号管理"
                SettingsPage.Data -> "数据管理"
                SettingsPage.FontSize -> "字体大小"
                SettingsPage.Personalize -> "个性化"
                SettingsPage.Context -> "上下文管理器"
                SettingsPage.About -> "关于"
                SettingsPage.Presets -> "预设管理"
            },
            onBack = {
                if (page == SettingsPage.Root) onClose() else page = SettingsPage.Root
            },
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            when (page) {
                SettingsPage.Root -> SettingsRoot(
                    state,
                    vm,
                    onOpen = { page = it },
                )
                SettingsPage.Account -> AccountPage(state, vm)
                SettingsPage.Data -> DataPage(state, vm, onExport, onImport)
                SettingsPage.FontSize -> FontSizePage(state, vm)
                SettingsPage.Personalize -> PersonalizePage(state, vm) { page = SettingsPage.Presets }
                SettingsPage.Context -> ContextPage(state, vm)
                SettingsPage.About -> AboutPage()
                SettingsPage.Presets -> PresetsPage(state, vm)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsHeader(title: String, onBack: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DSIconButton(
            icon = DsIcons.back,
            contentDescription = "返回",
            onClick = onBack,
            size = 40.dp,
            iconSize = 20.dp,
            tint = colors.textPrimary,
        )
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
    }
}

@Composable
private fun SettingsRoot(
    state: ChatUiState,
    vm: ChatViewModel,
    onOpen: (SettingsPage) -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val colors = LocalDeepSeekColors.current

    DSSectionLabel("账户")
    DSCard {
        NavRow(DsIcons.user, "账号管理", state.settings.userName.ifBlank { "用户" }) {
            onOpen(SettingsPage.Account)
        }
        DSDivider()
        NavRow(DsIcons.data, "数据管理") { onOpen(SettingsPage.Data) }
    }

    DSSectionLabel("应用")
    DSCard {
        NavRow(DsIcons.globe, "语言", localeLabel(state.settings.locale)) { sheet = "locale" }
        DSDivider()
        NavRow(DsIcons.light, "外观", themeLabel(state.settings.theme)) { sheet = "theme" }
        DSDivider()
        NavRow(DsIcons.textSelect, "字体大小") { onOpen(SettingsPage.FontSize) }
        DSDivider()
        NavRow(DsIcons.sliders, "个性化") { onOpen(SettingsPage.Personalize) }
        DSDivider()
        NavRow(DsIcons.browse, "位置信息", state.settings.location ?: "未设置") { sheet = "location" }
        DSDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(DsIcons.vibrate, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("震动反馈", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Text(
                    "操作与提示时轻微振动",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            DSSwitch(on = state.settings.haptics, onChange = vm::setHaptics)
        }
    }

    DSSectionLabel("语音")
    DSCard {
        NavRow(
            DsIcons.playMedia,
            "朗读音色",
            if (state.settings.ttsVoice == "tide") "暗潮（男声）" else "海星（女声）",
        ) { sheet = "voice" }
        DSDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(DsIcons.playMedia, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text("自动朗读", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
            DSSwitch(on = state.settings.autoReadAloud, onChange = vm::setAutoReadAloud)
        }
    }

    DSSectionLabel("开发者工具")
    DSCard {
        NavRow(DsIcons.think16, "上下文管理器") { onOpen(SettingsPage.Context) }
    }

    DSSectionLabel("关于")
    DSCard {
        NavRow(DsIcons.info, "关于应用") { onOpen(SettingsPage.About) }
    }

    when (sheet) {
        "locale" -> ChoiceSheet(
            title = "语言",
            options = listOf("system" to "跟随系统", "zh-CN" to "简体中文", "en-US" to "English"),
            selected = state.settings.locale,
            onSelect = { vm.setLocale(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "theme" -> ChoiceSheet(
            title = "外观",
            options = listOf("light" to "浅色", "dark" to "深色", "system" to "跟随系统"),
            selected = state.settings.theme,
            onSelect = { vm.setTheme(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "voice" -> ChoiceSheet(
            title = "朗读音色",
            options = listOf("stella" to "海星（女声）", "tide" to "暗潮（男声）"),
            selected = state.settings.ttsVoice,
            onSelect = { vm.setTtsVoice(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "location" -> LocationSheet(
            current = state.settings.location,
            onSave = { vm.setLocation(it); sheet = null },
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun AccountPage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        vm.setAvatar(uri)
    }
    var apiKey by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var userName by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    val uriHandler = LocalUriHandler.current

    DSCard {
        Row(
            Modifier.fillMaxWidth().clickable { pickAvatar.launch("image/*") }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DSAvatar(state.settings.avatarPath, state.settings.userName.ifBlank { "用户" }, size = 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("头像", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Text("点击更换；仅保存在本机", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            }
            Icon(DsIcons.chevronRight, contentDescription = null, tint = colors.textTertiary)
        }
        DSDivider(inset = 0.dp)
        Column(Modifier.padding(16.dp)) {
            Text("用户名", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = userName,
                onValueChange = { userName = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.codeBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    Box {
                        if (userName.isEmpty()) {
                            Text("输入用户名", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
                        }
                        inner()
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.setUserName(userName.trim()) }) { Text("保存") }
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    DSCard {
        Column(Modifier.padding(16.dp)) {
            Text("API Key", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.settings.hasApiKey) "已保存（Keystore 加密，仅本机）" else "未填写",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                singleLine = true,
                visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.codeBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    Box {
                        if (apiKey.isEmpty()) {
                            Text("输入新的 API Key", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
                        }
                        inner()
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "隐藏" else "显示") }
                TextButton(
                    onClick = {
                        vm.setApiKey(apiKey)
                        apiKey = ""
                    },
                    enabled = apiKey.isNotBlank(),
                ) { Text("保存并验证") }
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    DSCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("余额", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                val balance = state.balance
                Text(
                    when {
                        balance.loading -> "查询中…"
                        balance.error != null -> balance.error
                        balance.available == false -> "账号暂不可用"
                        balance.balances.isNotEmpty() -> balance.balances.joinToString(" · ") {
                            "${it.currency} ${it.totalBalance}"
                        }
                        else -> "填入 API Key 后可查询余额"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (balance.error != null) colors.danger else colors.textTertiary,
                )
            }
            TextButton(onClick = vm::loadBalance) { Text("查询余额") }
        }
        DSDivider()
        NavRow(DsIcons.browse, "更多账号信息", "前往") {
            runCatching { uriHandler.openUri("https://platform.deepseek.com/profile") }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "DeepSeek 未对第三方开放账号资料接口，昵称与头像无法同步官方账号，仅保存在本机。",
        style = MaterialTheme.typography.labelSmall,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DataPage(
    state: ChatUiState,
    vm: ChatViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    var confirmImport by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DSCard {
        NavRow(DsIcons.browse, "导入历史对话") { confirmImport = true }
        DSDivider()
        NavRow(DsIcons.textSelect, "导出历史对话") { onExport() }
        DSDivider()
        NavRow(DsIcons.trash, "删除历史对话", danger = true) { confirmDelete = true }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "导入会覆盖全部本地对话和附件；导出为 Portable v3 ZIP，不含 API Key。",
        style = MaterialTheme.typography.labelSmall,
        color = LocalDeepSeekColors.current.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    if (confirmImport) {
        ConfirmDialog(
            title = "确认导入历史对话？",
            body = "上传的历史对话会覆盖当前所有对话记录，是否确认导入？",
            confirm = "确认导入",
            onConfirm = { confirmImport = false; onImport() },
            onDismiss = { confirmImport = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "删除全部历史对话？",
            body = "删除后，历史对话、本地附件及未发送的草稿都将被清空且无法找回。",
            confirm = "删除",
            danger = true,
            onConfirm = { confirmDelete = false; vm.deleteAllSessions() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun FontSizePage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    val scales = io.github.citynanflower.deepseekchat.data.SettingsStore.FONT_SCALES
    var index by remember {
        mutableStateOf(
            scales.indexOfFirst { kotlin.math.abs(it - state.settings.fontSizeScale) < 0.01f }
                .takeIf { it >= 0 } ?: 2
        )
    }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(20.dp))
        Text("预览文字大小", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.codeBackground)
                .padding(16.dp)
        ) {
            Text(
                "你可以拖动滑块来调整字体大小。",
                fontSize = (16 * scales[index]).sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "如果在对话中遇到问题或有建议，欢迎随时告诉我。",
                fontSize = (14 * scales[index]).sp,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.height(20.dp))
        Slider(
            value = index.toFloat(),
            onValueChange = {
                index = it.toInt().coerceIn(0, scales.lastIndex)
                vm.setFontSizeScale(scales[index])
            },
            valueRange = 0f..scales.lastIndex.toFloat(),
            steps = scales.size - 2,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("小", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            Text("标准", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            Text("大", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("跟随系统", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
            DSSwitch(on = state.settings.fontSizeFollowSystem, onChange = vm::setFontSizeFollowSystem)
        }
    }
}

@Composable
private fun PersonalizePage(state: ChatUiState, vm: ChatViewModel, onPresets: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    DSCard {
        SwitchRow("思考内容自动折叠", state.settings.thinkingAutoCollapse, vm::setThinkingAutoCollapse)
        DSDivider()
        SwitchRow("自动整理记忆", state.settings.autoMemory, vm::setAutoMemory)
        DSDivider()
        NavRow(DsIcons.sliders, "预设管理") { onPresets() }
    }
    DSSectionLabel("默认模式")
    DSCard {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeId.entries.forEach { mode ->
                val selected = state.settings.defaultMode == mode.wire
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.brandSoft else colors.codeBackground)
                        .clickable { vm.setDefaultMode(mode) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) colors.brand else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        DSDivider()
        SwitchRow("开启模式选择", state.settings.showModeSelector, vm::setShowModeSelector)
    }
    DSSectionLabel("创作模型档")
    DSCard {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CreateTier.entries.forEach { tier ->
                val selected = state.settings.createModelTier == tier.wire
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.brandSoft else colors.codeBackground)
                        .clickable { vm.setCreateModelTier(tier) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tier.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) colors.brand else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextPage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    val session = state.active
    var confirmClear by remember { mutableStateOf(false) }
    DSCard {
        SwitchRow("启用上下文管理器", state.settings.contextManagerEnabled, vm::setContextManagerEnabled)
        DSDivider()
        SwitchRow("自动整理记忆", state.settings.autoMemory, vm::setAutoMemory)
    }
    Spacer(Modifier.height(10.dp))
    Text(
        if (state.settings.contextManagerEnabled) {
            "显示每条回答的 token 消耗与输入框上方的占用信息；开启预算裁剪和长期记忆注入。"
        } else {
            "已关闭：按完整历史发送，不注入长期记忆，也不显示 token 信息。"
        },
        style = MaterialTheme.typography.labelSmall,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    DSSectionLabel("预算档位")
    DSCard {
        ContextBudgetId.entries.forEach { budget ->
            val selected = state.settings.contextBudget == budget.wire
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { vm.setContextBudget(budget) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(budget.label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Text(budget.desc, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                }
                if (selected) SoftChip("当前", colors.brand)
            }
            if (budget != ContextBudgetId.entries.last()) DSDivider()
        }
    }
    if (session == null) {
        Spacer(Modifier.height(16.dp))
        Text(
            "打开一个对话后可使用上下文管理器",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textTertiary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        return
    }
    val usage = remember(session, state.settings.contextBudget, state.settings.contextManagerEnabled) {
        analyzeSessionContext(session, ContextBudgetId.from(state.settings.contextBudget), state.settings.contextManagerEnabled)
    }
    DSSectionLabel("当前对话")
    DSCard {
        Column(Modifier.padding(16.dp)) {
            Text("上下文占用", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.codeBackground)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(usage.percent / 100f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (usage.overSoftLimit) colors.danger else colors.brand)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "约 ${usage.contentTokens} / ${usage.limits.softLimit} tokens · 占用 ${usage.percent}%",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Text(
                "系统与记忆 ${usage.systemTokens} · 对话 ${usage.plan.includedTokens} · 输出预留 ${usage.outputReserve}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${usage.plan.includedRounds} / ${usage.plan.totalRounds} 轮进入请求（上限 ${usage.limits.recentRounds} 轮）",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            if (usage.plan.droppedRounds > 0) {
                Text(
                    "已裁掉最旧的 ${usage.plan.droppedRounds} 轮（约 ${usage.plan.totalTokens - usage.plan.includedTokens} tokens 未发送）",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            usage.lastUsage?.let { last ->
                Text(
                    "上一轮：输入 ${last.inputTotal}（缓存命中 ${last.cacheReadInputTokens}）· 输出 ${last.outputTokens} · 合计 ${last.total} tok",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        DSDivider()
        Column(Modifier.padding(16.dp)) {
            Text("长期记忆", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                session.memory?.takeIf { it.isNotBlank() }
                    ?: "尚未整理。整理后会把较早的对话压缩成摘要，跨会话保留要点；原始消息不会删除。",
                style = MaterialTheme.typography.bodySmall,
                color = if (session.memory.isNullOrBlank()) colors.textTertiary else colors.textSecondary,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = vm::compactContext, enabled = !state.streaming) { Text("整理上下文") }
                if (!session.memory.isNullOrBlank()) {
                    TextButton(onClick = { confirmClear = true }) { Text("清除记忆", color = colors.danger) }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "token 为字符近似估算，以服务端返回的 usage 为准。",
        style = MaterialTheme.typography.labelSmall,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    if (confirmClear) {
        ConfirmDialog(
            title = "清除长期记忆",
            body = "删除当前对话的长期记忆摘要，原始历史消息不受影响。",
            confirm = "清除",
            danger = true,
            onConfirm = { confirmClear = false; vm.clearMemory() },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun AboutPage() {
    val colors = LocalDeepSeekColors.current
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(24.dp))
        Icon(
            painter = androidx.compose.ui.res.painterResource(io.github.citynanflower.deepseekchat.R.drawable.ic_whale),
            contentDescription = null,
            tint = colors.brand,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("DeepSeek ChatBot", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        Text("版本 0.1.0", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        Spacer(Modifier.height(20.dp))
        Text(
            "本项目是基于官方开源示例的非官方客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。所有请求由你的 API Key 直连官方接口，对话数据仅保存在本机。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = {
            runCatching { uriHandler.openUri("https://github.com/citynanflower/deepseek-chatbot") }
        }) { Text("GitHub 项目主页") }
        TextButton(onClick = {
            runCatching { uriHandler.openUri("https://github.com/citynanflower/deepseek-chatbot/issues") }
        }) { Text("帮助与反馈") }
    }
}

@Composable
private fun PresetsPage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    var editing by remember { mutableStateOf<LocalPreset?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LocalPreset?>(null) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "内置「大肥鱼」+ 自建创作预设",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { creating = true }) {
            Icon(DsIcons.plusCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("新建预设")
        }
    }
    Spacer(Modifier.height(8.dp))
    state.presets.forEach { preset ->
        DSCard(Modifier.padding(bottom = 8.dp)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(preset.name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        if (preset.id == io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID) {
                            Spacer(Modifier.width(6.dp))
                            SoftChip("内置", colors.brand)
                        }
                    }
                    Text(
                        preset.system.take(60).replace('\n', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = { editing = preset }) { Text("编辑") }
                if (preset.id != io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID) {
                    TextButton(onClick = { deleting = preset }) { Text("删除", color = colors.danger) }
                }
            }
        }
    }
    if (creating || editing != null) {
        PresetEditDialog(
            preset = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { name, system ->
                vm.savePreset(editing?.id, name, system)
                creating = false
                editing = null
            },
        )
    }
    deleting?.let { preset ->
        ConfirmDialog(
            title = "删除预设",
            body = "确定删除预设「${preset.name}」？删除后不影响已有会话。",
            confirm = "删除",
            danger = true,
            onConfirm = { vm.deletePreset(preset.id.orEmpty()); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun PresetEditDialog(
    preset: LocalPreset?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(preset?.name.orEmpty()) }
    var system by remember { mutableStateOf(preset?.system.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (preset == null) "新建预设" else "编辑预设") },
        text = {
            Column {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalDeepSeekColors.current.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LocalDeepSeekColors.current.codeBackground)
                        .padding(12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                Text("预设名称", style = MaterialTheme.typography.bodyMedium, color = LocalDeepSeekColors.current.textTertiary)
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                BasicTextField(
                    value = system,
                    onValueChange = { system = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalDeepSeekColors.current.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LocalDeepSeekColors.current.codeBackground)
                        .padding(12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (system.isEmpty()) {
                                Text(
                                    "描述 AI 的人设、写作风格与禁忌……",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalDeepSeekColors.current.textTertiary,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, system) }, enabled = name.isNotBlank() && system.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

// ---------------------------------------------------------------------------
// 通用设置组件
// ---------------------------------------------------------------------------

@Composable
private fun NavRow(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    value: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    DSRow(icon = icon, label = label, value = value, danger = danger, onClick = onClick) {
        Icon(
            DsIcons.chevronRight,
            contentDescription = null,
            tint = LocalDeepSeekColors.current.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalDeepSeekColors.current.textPrimary, modifier = Modifier.weight(1f))
        DSSwitch(on = checked, onChange = onChange)
    }
}

@Composable
private fun ChoiceSheet(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            options.forEach { (value, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(value) }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (value == selected) SoftChip("已选", LocalDeepSeekColors.current.brand)
                }
            }
        }
    }
}

@Composable
private fun LocationSheet(current: String?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(current.orEmpty()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("位置信息", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "仅用于智能搜索的地域提示，不会上传位置。",
                style = MaterialTheme.typography.labelSmall,
                color = LocalDeepSeekColors.current.textTertiary,
            )
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalDeepSeekColors.current.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LocalDeepSeekColors.current.codeBackground)
                    .padding(12.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text("如：广东省 深圳市 / 海外", style = MaterialTheme.typography.bodyMedium, color = LocalDeepSeekColors.current.textTertiary)
                        }
                        inner()
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onSave(null) }) { Text("清除") }
                TextButton(onClick = { onSave(value.trim().takeIf { it.isNotBlank() }) }) { Text("保存") }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = if (danger) LocalDeepSeekColors.current.danger else LocalDeepSeekColors.current.brand)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun localeLabel(value: String): String = when (value) {
    "zh-CN" -> "简体中文"
    "en-US" -> "English"
    else -> "跟随系统"
}

private fun themeLabel(value: String): String = when (value) {
    "light" -> "浅色"
    "dark" -> "深色"
    else -> "跟随系统"
}
