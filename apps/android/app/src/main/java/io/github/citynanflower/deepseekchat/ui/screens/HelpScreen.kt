package io.github.citynanflower.deepseekchat.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.MarkdownText
import io.github.citynanflower.deepseekchat.ui.components.SoftChip
import io.github.citynanflower.deepseekchat.ui.components.DsIcons

private data class HelpArticle(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
)

private val HELP_CATEGORIES = listOf(
    "开始使用",
    "对话与模式",
    "附件与文件",
    "上下文与记忆",
    "历史与归档",
    "语音",
    "分享",
    "设置与外观",
    "隐私与安全",
    "已知限制",
)

private val HELP_ARTICLES = listOf(
    HelpArticle(
        "start-1", "开始使用", "如何开始使用？",
        "1. 打开 https://platform.deepseek.com/api_keys 创建 API Key。\n" +
            "2. 回到本应用，在「账号管理」或首次启动的提示中填入 Key。\n" +
            "3. 在欢迎页选择模式，输入问题即可。\n\n" +
            "本应用不代注册、不代登录、不自动创建 Key；所有请求由你的 Key 直连官方接口。",
    ),
    HelpArticle(
        "start-2", "开始使用", "API Key 保存在哪里？会同步吗？",
        "不会同步。Web 端保存在浏览器 localStorage；Android 端使用系统 Keystore AES-GCM 加密后保存在应用私有目录。Key 不会进入日志、埋点、归档、分享或崩溃上报。",
    ),
    HelpArticle(
        "start-3", "开始使用", "为什么需要自己填写 API Key（BYOK）？",
        "本应用是非官方客户端，不提供代理服务，也不接触你的账号。BYOK 让你直接使用官方接口，费用与额度由官方平台结算，应用本身不收取费用。",
    ),
    HelpArticle(
        "start-4", "开始使用", "提示「API Key 无效」怎么办？",
        "请检查：\n" +
            "- Key 是否复制完整（以 sk- 开头）；\n" +
            "- 是否已在官方平台删除或重置；\n" +
            "- 账号是否欠费或被停用；\n" +
            "- 网络是否能访问 api.deepseek.com。\n\n" +
            "确认后在「账号管理」重新填写并点击「保存并验证」。",
    ),
    HelpArticle(
        "start-5", "开始使用", "如何查看余额？",
        "进入「账号管理 → 余额 → 查询余额」。查询使用 GET /user/balance，不产生模型费用。余额与充值以官方平台为准。",
    ),
    HelpArticle(
        "dialog-1", "对话与模式", "极速、专家、创作三种模式有什么区别？",
        "- **极速（chat）**：deepseek-flash，速度快，支持深度思考与智能搜索开关。\n" +
            "- **专家（expert）**：deepseek-v4-pro，更长输出上限，适合复杂推理与长文；不支持图片输入。\n" +
            "- **创作（create）**：强制关闭思考，携带采样温度，支持预设/体裁/温度；标题在回答结束后单独生成。",
    ),
    HelpArticle(
        "dialog-2", "对话与模式", "会话中能切换模式吗？",
        "不能。模式在创建会话时绑定，之后只读，避免同一会话的请求策略前后不一致。想换模式请开启新对话。",
    ),
    HelpArticle(
        "dialog-3", "对话与模式", "深度思考开关有什么作用？",
        "开启后模型先输出思考过程再回答，适合数学、代码、逻辑推理。专家模式也可手动开关；创作模式固定关闭。思考过程会折叠显示，不进入后续上下文。",
    ),
    HelpArticle(
        "dialog-4", "对话与模式", "智能搜索怎么用？",
        "极速模式下打开「智能搜索」，模型会按需调用联网搜索与网页阅读工具，并在回答中给出引用角标与来源列表。专家/创作模式不声明服务端搜索工具。",
    ),
    HelpArticle(
        "dialog-5", "对话与模式", "预设、体裁、温度是什么？",
        "仅创作模式可用：\n" +
            "- **预设**：会话级 system 快照，例如内置「大肥鱼的小说工坊」；\n" +
            "- **体裁**：小说/散文/诗歌/剧本/文案，追加写作指令；\n" +
            "- **温度**：0.85–1.00，越高越发散；仅在非思考请求生效。",
    ),
    HelpArticle(
        "dialog-6", "对话与模式", "如何重新生成或继续生成？",
        "回答下方图标行：\n" +
            "- 「重新生成」会为同一个问题创建新的回答分支，可用左右箭头切换版本；\n" +
            "- 被停止或达到输出上限的回答可「继续生成」，复用已有正文作为前缀。",
    ),
    HelpArticle(
        "file-1", "附件与文件", "支持哪些附件？",
        "支持图片、PDF、Word、Excel、PPT、文本与常见代码文件。图片需要当前模型支持视觉（deepseek-flash）；v4-pro 为纯文本模型，添加图片会被拦截。",
    ),
    HelpArticle(
        "file-2", "附件与文件", "附件会上传到哪？",
        "附件通过官方 Files API 上传，返回 file_id 后随消息引用。原件同时复制到本机应用私有目录，便于重传与导出；API Key 不会随附件上传。",
    ),
    HelpArticle(
        "file-3", "附件与文件", "导出归档会包含附件吗？",
        "图片原件会打包进 Portable v3 ZIP；其他附件只保留文件名/大小等元数据，不打包原件，避免归档过大与格式兼容问题。",
    ),
    HelpArticle(
        "file-4", "附件与文件", "上传失败怎么办？",
        "常见原因：单个文件过大、格式不支持、网络中断、官方接口繁忙。移除后重试；仍失败可换较小文件或稍后再试。",
    ),
    HelpArticle(
        "ctx-1", "上下文与记忆", "上下文管理器是什么？",
        "默认关闭。开启后：按预算档位裁剪最旧对话轮次、注入长期记忆摘要、显示每条回答的 token 与输入框上方的占用卡片、支持手动「整理上下文」。",
    ),
    HelpArticle(
        "ctx-2", "上下文与记忆", "预算档位如何选择？",
        "- **保守**：32K / 10 轮，适合成本敏感；\n" +
            "- **日常**：64K / 20 轮，默认；\n" +
            "- **大窗口**：128K / 30 轮，适合长文档/长会话，但输入 token 费用更高。",
    ),
    HelpArticle(
        "ctx-3", "上下文与记忆", "整理上下文会删除历史吗？",
        "不会。整理只是用 flash 生成一段长期记忆摘要，原始消息完整保留在本地可回看；摘要注入后续请求的 system。可随时清除记忆。",
    ),
    HelpArticle(
        "ctx-4", "上下文与记忆", "自动整理记忆会产生费用吗？",
        "会。它会在回答完成且上下文被裁剪/接近阈值时额外发一次摘要请求。可在「个性化」或「上下文管理器」里关闭。",
    ),
    HelpArticle(
        "archive-1", "历史与归档", "导入导出是什么格式？",
        "Portable v3 ZIP（manifest export_format_version = 3），与官方 chat-demo 兼容；我们的模式/预设/记忆/置顶放在 x_deepseek_chatbot 扩展里，官方导入器会忽略。",
    ),
    HelpArticle(
        "archive-2", "历史与归档", "能把归档导入官方 App 或网页吗？",
        "不能。官方消费端目前只有导出、没有导入入口。官方侧可导入的目标是官方 chat-demo / DSH；本应用 Web 与 Android 之间可双向无损导入。",
    ),
    HelpArticle(
        "archive-3", "历史与归档", "导入会覆盖现有对话吗？",
        "会。导入是「整体替换」：先校验 ZIP，再替换本地会话目录；失败会保留原数据。导入前建议先导出备份。",
    ),
    HelpArticle(
        "archive-4", "历史与归档", "会话数据存在哪里？",
        "Web 存在 IndexedDB；Android 每个会话一个本地 JSON 文件，写入采用临时文件 + rename，避免中途被杀导致截断。",
    ),
    HelpArticle(
        "voice-1", "语音", "语音输入和实时通话有什么区别？",
        "- **语音输入**：把一段话转成文字填入输入框，两端都有；\n" +
            "- **实时语音通话**：连续聆听、自动断句、语音回答、可打断，仅 Android App 提供。",
    ),
    HelpArticle(
        "voice-2", "语音", "Web 为什么没有语音通话？",
        "产品分工如此：Web 定位桌面/平板，实时通话依赖原生音频采集、回声消除、前台服务与锁屏保持，放在 Android App 更可靠。",
    ),
    HelpArticle(
        "voice-3", "语音", "朗读音色怎么选？",
        "「设置 → 朗读音色」可选海星（女声，stella）或暗潮（男声，tide）。自动朗读开关只影响新回答是否自动播放。",
    ),
    HelpArticle(
        "share-1", "分享", "如何分享对话？",
        "会话页右上角「分享」，按轮选择用户提问/助手回答，生成分享图或导出 Markdown；也支持系统分享面板。分享内容不包含 API Key。",
    ),
    HelpArticle(
        "share-2", "分享", "分享链接是加密的吗？",
        "当前版本以本地图片/Markdown/系统分享为主；加密链接属于后续可选能力，尚未默认开启。",
    ),
    HelpArticle(
        "settings-1", "设置与外观", "如何切换深色模式？",
        "「设置 → 外观」可选浅色/深色/跟随系统。移动端字号可在「字体大小」里 7 档调整，或跟随系统。",
    ),
    HelpArticle(
        "settings-2", "设置与外观", "支持哪些语言？",
        "简体中文与 English，默认跟随系统。切换后界面文案即时生效。",
    ),
    HelpArticle(
        "settings-3", "设置与外观", "震动反馈可以关吗？",
        "可以。「设置 → 震动反馈」关闭后，发送、切换、成功/错误等语义震动不再触发。",
    ),
    HelpArticle(
        "privacy-1", "隐私与安全", "我的对话会被上传吗？",
        "对话只在你发请求时发送给官方 API；应用本身没有后端，不做统计上报。会话历史、附件、设置都保存在本机。",
    ),
    HelpArticle(
        "privacy-2", "隐私与安全", "API Key 会出现在归档或分享里吗？",
        "不会。归档只包含会话与图片；分享图/Markdown 不含 Key；设置与 Key 都不进入导出。",
    ),
    HelpArticle(
        "privacy-3", "隐私与安全", "清除应用数据会怎样？",
        "会删除本地会话、附件、设置与加密 Key（Android 还会使 Keystore 密钥失效）。操作前请先导出备份。",
    ),
    HelpArticle(
        "limit-1", "已知限制", "为什么有些公式/图表显示为代码？",
        "App 端 Markdown 使用原生渲染，复杂 LaTeX 与 Mermaid 目前以代码块展示；Web 端支持 KaTeX 与 Mermaid。后续会补齐原生渲染。",
    ),
    HelpArticle(
        "limit-2", "已知限制", "这是官方应用吗？",
        "不是。本项目是基于官方开源示例的非官方客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。",
    ),
    HelpArticle(
        "limit-3", "已知限制", "遇到问题如何反馈？",
        "点击本页底部「提交反馈」，会打开 GitHub Issues；请附上复现步骤、系统版本与错误提示，不要粘贴 API Key 或完整对话内容。",
    ),
)

@Composable
fun HelpScreen(onClose: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var openArticle by remember { mutableStateOf<HelpArticle?>(null) }
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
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
                onClick = {
                    if (openArticle != null) openArticle = null else onClose()
                },
                size = 40.dp,
                iconSize = 20.dp,
            )
            Text(
                "帮助与反馈",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
        }
        if (openArticle != null) {
            ArticleDetail(openArticle!!, Modifier.weight(1f))
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(io.github.citynanflower.deepseekchat.R.drawable.ic_whale),
                        contentDescription = null,
                        tint = colors.brand,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("DeepSeek ChatBot 帮助中心", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            "按产品特性整理；找不到答案可提交反馈",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(colors.codeBackground)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(DsIcons.search, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.brand),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) {
                                    Text("搜索问题", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
                                }
                                inner()
                            }
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip("全部", category == null) { category = null }
                    HELP_CATEGORIES.forEach { item ->
                        FilterChip(item, category == item) { category = if (category == item) null else item }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val filtered = HELP_ARTICLES.filter { article ->
                    (category == null || article.category == category) &&
                        (query.isBlank() || article.question.contains(query, ignoreCase = true) ||
                            article.answer.contains(query, ignoreCase = true))
                }
                if (filtered.isEmpty()) {
                    Text(
                        "未找到相关问题，试试提交反馈。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    filtered.forEach { article ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { openArticle = article }
                                .padding(horizontal = 4.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    article.question,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    article.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary,
                                )
                            }
                            Icon(
                                DsIcons.chevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text("仍未解决？", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Text(
                        "提交到 GitHub Issues；请附复现步骤与系统版本，不要粘贴 API Key 或完整对话。",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/citynanflower/deepseek-chatbot/issues/new/choose")
                            }
                        }) {
                            Icon(DsIcons.link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("提交反馈")
                        }
                        TextButton(onClick = {
                            clipboard.setText(
                                AnnotatedString(
                                    "App: DeepSeek ChatBot Android 0.1.0\n" +
                                        "System: Android ${android.os.Build.VERSION.RELEASE}\n" +
                                        "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
                                )
                            )
                        }) { Text("复制设备信息") }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun ArticleDetail(article: HelpArticle, modifier: Modifier) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        SoftChip(article.category, colors.brand)
        Spacer(Modifier.height(10.dp))
        Text(
            article.question,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))
        MarkdownText(article.answer)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    Box(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.brandSoft else colors.codeBackground)
            .border(
                1.dp,
                if (selected) colors.brandSoftBorder else androidx.compose.ui.graphics.Color.Transparent,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.brand else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
