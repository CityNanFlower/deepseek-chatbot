package io.github.citynanflower.deepseekchat.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import io.github.citynanflower.deepseekchat.archive.PortableMessage
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.archive.displayText
import io.github.citynanflower.deepseekchat.archive.responseText
import io.github.citynanflower.deepseekchat.archive.thinkingText
import io.github.citynanflower.deepseekchat.archive.visibleMessages
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepSeekApp(state: ChatUiState, vm: ChatViewModel) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(!state.hasApiKey) }
    var apiKeyDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val openExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? -> uri?.let(vm::exportArchive) }
    val openImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let(vm::importArchive) }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbar.showSnackbar(it)
            vm.consumeNotice()
        }
    }
    LaunchedEffect(state.active?.messages?.size, state.active?.messages?.lastOrNull()?.fragments) {
        val count = state.active?.visibleMessages()?.size ?: 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            title = { Text("填写 API Key") },
            text = {
                Column {
                    Text("Key 只保存在本机（Android Keystore 加密）。", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        placeholder = { Text("sk-...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setApiKey(apiKeyDraft)
                    showKeyDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showKeyDialog = false }) { Text("稍后") }
            },
        )
    }
    if (showSettings) {
        SettingsDialog(
            state = state,
            vm = vm,
            onClose = { showSettings = false },
            onExport = { openExport.launch("deepseek_data-${System.currentTimeMillis()}.zip") },
            onImport = { openImport.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    "DeepSeek Chatbot",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(20.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(onClick = {
                        vm.newChat()
                        scope.launch { drawerState.close() }
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("新对话")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn {
                    items(state.sessions, key = { it.id }) { session ->
                        NavigationDrawerItem(
                            label = { Text(session.title) },
                            selected = state.active?.id == session.id,
                            onClick = {
                                vm.openSession(session.id)
                                scope.launch { drawerState.close() }
                            },
                            badge = {
                                IconButton(onClick = { vm.deleteSession(session.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除")
                                }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
        },
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(state.active?.title?.takeIf { it.isNotBlank() } ?: "DeepSeek Chatbot")
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "会话")
                        }
                    },
                    actions = {
                        IconButton(onClick = vm::newChat) {
                            Icon(Icons.Default.Add, contentDescription = "新对话")
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "设置")
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                val active = state.active
                val messages = active?.visibleMessages().orEmpty()
                if (active == null || messages.isEmpty()) {
                    Welcome(
                        mode = state.welcomeMode,
                        onMode = vm::setWelcomeMode,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageRow(message)
                        }
                    }
                }
                InputBar(state = state, vm = vm)
            }
        }
    }
}

@Composable
private fun Welcome(mode: String, onMode: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.width(64.dp).height(64.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("DS", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(16.dp))
        Text("你好，我能帮什么忙吗？", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("chat" to "极速模式", "expert" to "专家模式", "create" to "创作模式").forEach { (id, label) ->
                TextButton(onClick = { onMode(id) }) {
                    Text(label, color = if (mode == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MessageRow(message: PortableMessage) {
    val isUser = message.role == "USER"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.86f)
                .background(
                    if (isUser) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
        ) {
            if (!isUser) {
                val thinking = message.thinkingText()
                if (thinking.isNotBlank()) {
                    Text("思考中…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                }
            }
            Text(
                message.displayText().ifBlank { if (message.status == "WIP") "…" else "" },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun InputBar(state: ChatUiState, vm: ChatViewModel) {
    val mode = state.active?.extension?.mode_id ?: state.welcomeMode
    Column(Modifier.fillMaxWidth().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (mode == "chat") {
                Switch(checked = state.thinking, onCheckedChange = vm::setThinking)
                Text("思考", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                Switch(checked = state.search, onCheckedChange = vm::setSearch)
                Text("搜索", style = MaterialTheme.typography.labelMedium)
            } else {
                Text(
                    if (mode == "expert") "专家模式" else "创作模式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::setInput,
                modifier = Modifier.weight(1f),
                placeholder = { Text("给 DeepSeek 发送消息") },
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { vm.send() }),
            )
            Spacer(Modifier.width(8.dp))
            if (state.streaming) {
                IconButton(onClick = vm::stop) {
                    Icon(Icons.Default.Stop, contentDescription = "停止")
                }
            } else {
                IconButton(onClick = vm::send, enabled = state.input.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    state: ChatUiState,
    vm: ChatViewModel,
    onClose: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    var key by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("设置") },
        text = {
            Column {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(if (state.hasApiKey) "更换 API Key" else "API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("深度思考", modifier = Modifier.weight(1f))
                    Switch(checked = state.thinking, onCheckedChange = vm::setThinking)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("智能搜索", modifier = Modifier.weight(1f))
                    Switch(checked = state.search, onCheckedChange = vm::setSearch)
                }
                Spacer(Modifier.height(12.dp))
                Text("会话归档（Portable v3）", style = MaterialTheme.typography.labelLarge)
                Row {
                    TextButton(onClick = onExport) { Text("导出全部") }
                    TextButton(onClick = onImport) { Text("导入覆盖") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (key.isNotBlank()) vm.setApiKey(key)
                onClose()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("关闭") } },
    )
}
