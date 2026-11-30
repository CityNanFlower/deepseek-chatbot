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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.MarkdownText
import io.github.citynanflower.deepseekchat.ui.components.SoftChip
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.WhaleMark
import io.github.citynanflower.deepseekchat.ui.i18n.tr

private data class HelpArticle(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
)

/** 分类：对齐官方 FAQ 的横向分类条，最后一项为意见反馈 */
private val HELP_CATEGORIES: List<String> get() = listOf(
    tr("账号与 Key"),
    tr("使用引导"),
    tr("对话问题"),
    tr("数据与隐私"),
    tr("意见反馈"),
)

/** 旧文章分类 → 新分类：文章正文保留，只重构导航分类 */
private fun helpCategoryOf(article: HelpArticle): String = when (article.category) {
    tr("开始使用") -> tr("账号与 Key")
    tr("对话与模式"), tr("附件与文件"), tr("上下文与记忆"), tr("语音"), tr("分享") -> tr("对话问题")
    tr("历史与归档"), tr("隐私与安全") -> tr("数据与隐私")
    else -> tr("使用引导")
}

private val HELP_ARTICLES: List<HelpArticle> get() = listOf(
    HelpArticle(
        "start-1", tr("开始使用"), tr("如何开始使用？"),
        tr("1. 在 DeepSeek 开放平台创建 API Key。\n") +
            tr("2. 回到本应用，在「账号管理」或首次启动页填入 Key。\n") +
            tr("3. 在欢迎页选择模式，输入问题即可。\n\n") +
            tr("本应用不代注册、不代登录、不自动创建 Key；请求由你的 Key 直连官方接口。"),
    ),
    HelpArticle(
        "start-2", tr("开始使用"), tr("API Key 保存在哪里？会同步吗？"),
        tr("不会同步。Key 仅加密保存在本机，不进日志、归档、分享或崩溃上报。"),
    ),
    HelpArticle(
        "start-3", tr("开始使用"), tr("为什么需要自己填写 API Key（BYOK）？"),
        tr("本应用是非官方客户端，不提供代理服务，也不接触你的账号。BYOK 让你直接使用官方接口，费用与额度由官方平台结算，应用本身不收取费用。"),
    ),
    HelpArticle(
        "start-4", tr("开始使用"), tr("提示「API Key 无效」怎么办？"),
        tr("请检查：\n") +
            tr("- Key 是否复制完整（以 sk- 开头）；\n") +
            tr("- 是否已在官方平台删除或重置；\n") +
            tr("- 账号是否欠费或被停用；\n") +
            tr("- 网络是否能访问 api.deepseek.com。\n\n") +
            tr("确认后在「账号管理」重新填写并点击「保存并验证」。"),
    ),
    HelpArticle(
        "start-5", tr("开始使用"), tr("如何查看余额？"),
        tr("进入「账号管理 → 余额」查询。余额与充值以官方平台为准。"),
    ),
    HelpArticle(
        "dialog-1", tr("对话与模式"), tr("极速、专家、创作三种模式有什么区别？"),
        tr("- **极速（chat）**：deepseek-flash，速度快，支持深度思考与智能搜索开关。\n") +
            tr("- **专家（expert）**：deepseek-v4-pro，更长输出上限，适合复杂推理与长文；不支持图片输入。\n") +
            tr("- **创作（create）**：强制关闭思考，携带采样温度，支持预设/体裁/温度；标题在回答结束后单独生成。"),
    ),
    HelpArticle(
        "dialog-2", tr("对话与模式"), tr("会话中能切换模式吗？"),
        tr("不能。模式在创建会话时绑定，之后只读，避免同一会话的请求策略前后不一致。想换模式请开启新对话。"),
    ),
    HelpArticle(
        "dialog-3", tr("对话与模式"), tr("深度思考开关有什么作用？"),
        tr("开启后模型先输出思考过程再回答，适合数学、代码、逻辑推理。专家模式也可手动开关；创作模式固定关闭。思考过程不进入后续上下文。"),
    ),
    HelpArticle(
        "dialog-4", tr("对话与模式"), tr("智能搜索怎么用？"),
        tr("极速/专家模式都可以打开「智能搜索」。极速调用 DeepSeek 的搜索与网页阅读工具，回答里带引用角标与来源列表；专家调用标准服务端搜索工具，返回来源列表（通常不带文中角标）。创作模式不声明搜索工具。"),
    ),
    HelpArticle(
        "dialog-5", tr("对话与模式"), tr("预设、体裁、温度是什么？"),
        tr("仅创作模式可用：\n") +
            tr("- **预设**：会话级 system 快照，例如内置「大肥鱼的小说工坊」；\n") +
            tr("- **体裁**：小说/散文/诗歌/剧本/文案，追加写作指令；\n") +
            tr("- **温度**：0.85–1.00，越高越发散；仅在非思考请求生效。"),
    ),
    HelpArticle(
        "dialog-6", tr("对话与模式"), tr("如何重新生成或继续生成？"),
        tr("回答下方图标行：\n") +
            tr("- 「重新生成」会为同一个问题创建新的回答分支，可用左右箭头切换版本；每次调用都会计费；\n") +
            tr("- 被停止或达到输出上限的回答可「继续生成」，复用已有正文作为前缀。"),
    ),
    HelpArticle(
        "dialog-7", tr("对话与模式"), tr("联网搜索会计费吗？"),
        tr("不会单独计费。搜索与网页抓取的工具调用本身免费，结果会拼入上下文，按模型 Token 用量计费。"),
    ),
    HelpArticle(
        "dialog-9", tr("对话与模式"), tr("为什么首轮输入 token 偏高？"),
        tr("极速模式声明联网工具时，服务端会注入完整的工具定义，首轮输入会偏高；后续轮次复用缓存前缀。") +
            tr("上下文占用卡里的「工具定义」一栏就是这部分估算（约 1K tokens）。"),
    ),
    HelpArticle(
        "dialog-8", tr("对话与模式"), tr("输入框下方的统计卡怎么看？"),
        tr("开启上下文与记忆后显示：会话统计（总轮数与平均输出速度，纯生成耗时口径，不含首字等待与工具搜索等待）、Token 用量（当前分支累计与缓存命中率）、上下文（当前窗口占用）、费用（累计估算）。回答操作行的用量按钮和长按「本轮用量」不受开关影响。"),
    ),
    HelpArticle(
        "file-1", tr("附件与文件"), tr("支持哪些附件？"),
        tr("支持图片、PDF、Word、Excel、PPT、文本与常见代码文件。图片需要当前模型支持视觉（deepseek-flash）；v4-pro 为纯文本模型，添加图片会被拦截。"),
    ),
    HelpArticle(
        "file-2", tr("附件与文件"), tr("附件会上传到哪？"),
        tr("附件通过官方 Files API 上传，返回 file_id 后随消息引用。原件同时复制到本机应用私有目录，便于重传与导出；API Key 不会随附件上传。"),
    ),
    HelpArticle(
        "file-3", tr("附件与文件"), tr("导出归档会包含附件吗？"),
        tr("图片原件会打包进 Portable v3 ZIP；其他附件只保留文件名/大小等元数据，不打包原件，避免归档过大与格式兼容问题。"),
    ),
    HelpArticle(
        "file-4", tr("附件与文件"), tr("上传失败怎么办？"),
        tr("常见原因：单个文件过大、格式不支持、网络中断、官方接口繁忙。移除后重试；仍失败可换较小文件或稍后再试。"),
    ),
    HelpArticle(
        "ctx-1", tr("上下文与记忆"), tr("「上下文与记忆」是什么？"),
        tr("默认关闭。开启后：按 token 预算裁剪最旧对话、注入长期记忆摘要、显示输入框下方统计卡与消息 token 行，并支持手动「整理上下文」。"),
    ),
    HelpArticle(
        "ctx-2", tr("上下文与记忆"), tr("预算档位如何选择？"),
        tr("默认「跟随模式」：极速 128K，专家与创作 256K（长篇需要连续长窗，缓存命中价低）。\n") +
            tr("也可改成固定档：\n") +
            tr("- **保守**：32K，适合成本敏感；\n") +
            tr("- **日常**：64K；\n") +
            tr("- **大窗口**：128K，适合长文档/长会话，但输入 Token 费用更高。\n\n") +
            tr("只按 Token 预算裁剪，不再限制轮数；始终保留最新一轮。管理器关闭时整块设置不生效。"),
    ),
    HelpArticle(
        "ctx-5", tr("上下文与记忆"), tr("占用数字是怎么算的？"),
        tr("有服务端用量时优先用实测：上一轮实际总输入（未命中 + 缓存写入 + 缓存命中）+ 本轮新增消息的估算；") +
            tr("首次对话、导入会话或关闭管理器时退回本地估算（界面加「≈」区分）。\n\n") +
            tr("估算口径：输出预留按模式（极速/专家 8K，创作 64K），工具定义按约 1K tokens 计入（服务端会注入完整定义）；") +
            tr("上限是本地软预算（32/64/128K），不是服务端硬窗口（1M）。"),
    ),
    HelpArticle(
        "ctx-6", tr("上下文与记忆"), tr("整理记忆有冷却吗？"),
        tr("有。同一会话整理后 5 分钟内、或不足 8 轮，再次整理会被置灰，按钮下方显示剩余时间与剩余轮数；") +
            tr("自动整理与手动整理共用这套冷却。整理会产生一次摘要请求并计入消耗。"),
    ),
    HelpArticle(
        "ctx-3", tr("上下文与记忆"), tr("整理上下文会删除历史吗？"),
        tr("不会。整理只是用 flash 生成一段长期记忆摘要，原始消息完整保留在本地可回看；摘要注入后续请求的 system。可随时清除记忆。"),
    ),
    HelpArticle(
        "ctx-4", tr("上下文与记忆"), tr("自动整理记忆会产生费用吗？"),
        tr("会。回答完成且上下文需要整理时，会额外发一次摘要请求。入口在「上下文与记忆」。"),
    ),
    HelpArticle(
        "archive-1", tr("历史与归档"), tr("导入导出是什么格式？"),
        tr("Portable v3 ZIP，与官方 chat-demo 兼容；本应用的模式、预设与记忆放在扩展字段里，官方导入器会忽略。"),
    ),
    HelpArticle(
        "archive-2", tr("历史与归档"), tr("能把归档导入官方 App 或网页吗？"),
        tr("不能。官方消费端没有导入入口；官方侧可导入的目标是官方 chat-demo / DSH。本应用 Web 与 Android 之间可双向导入。"),
    ),
    HelpArticle(
        "archive-3", tr("历史与归档"), tr("导入会覆盖现有对话吗？"),
        tr("不会。导入会与本地对话合并；失败会保留原数据。导入前建议先导出备份。"),
    ),
    HelpArticle(
        "archive-4", tr("历史与归档"), tr("会话数据存在哪里？"),
        tr("Web 存在浏览器 IndexedDB；Android 每个会话一个本地 JSON 文件，采用原子写入，避免中途中断导致截断。"),
    ),
    HelpArticle(
        "archive-5", tr("历史与归档"), tr("卸载后重装，对话还在吗？"),
        tr("会话存在应用私有目录，卸载默认清除。三种情况可能保留：① 卸载时系统询问「是否保留应用数据」，选择保留；") +
            tr("② 系统云备份已备份（仅会话与设置，不含附件）；③ 换机迁移（会话+附件全带）。") +
            tr("以上恢复后都需要重新填写 API Key（加密密钥随卸载失效）。最可靠的完整备份（含附件、可跨设备）") +
            tr("请使用「导出全部会话」ZIP，并在重装后用导入恢复。"),
    ),
    HelpArticle(
        "archive-6", tr("历史与归档"), tr("缓存占用空间吗？如何清理？"),
        tr("会。朗读音频、更新安装包、网络图片、分享/摘录临时图等都在「设置 → 数据管理 → 存储与缓存」按分类展示，可勾选清理。会话和附件原件不会被缓存清理删除，导出对话仍会包含图片。"),
    ),
    HelpArticle(
        "voice-1", tr("语音"), tr("语音输入和实时通话有什么区别？"),
        tr("- **语音输入**：把一段话转成文字填入输入框，两端都有；\n") +
            tr("- **实时语音通话**：连续聆听、自动断句、语音回答、可打断，仅 Android App 提供。"),
    ),
    HelpArticle(
        "voice-2", tr("语音"), tr("Web 为什么没有语音通话？"),
        tr("产品分工如此：Web 定位桌面/平板，实时通话依赖原生音频采集、回声消除、前台服务与锁屏保持，放在 Android App 更可靠。"),
    ),
    HelpArticle(
        "voice-3", tr("语音"), tr("朗读音色怎么选？"),
        tr("「设置 → 朗读音色」可选海星（女声，stella）或暗潮（男声，tide）。自动朗读开关只影响新回答是否自动播放。"),
    ),
    HelpArticle(
        "voice-4", tr("语音"), tr("重复朗读会产生费用吗？"),
        tr("不会重复计费。同一条回答第一次朗读会请求 TTS 并缓存音频，之后再次朗读直接播放缓存；更换音色或回答内容变化才会重新生成。缓存可在「设置 → 数据管理 → 存储与缓存」清理。"),
    ),
    HelpArticle(
        "share-1", tr("分享"), tr("如何分享对话？"),
        tr("会话页右上角「分享」，按轮选择用户提问/助手回答，生成分享图或导出 Markdown；也支持系统分享面板。分享内容不包含 API Key。"),
    ),
    HelpArticle(
        "share-2", tr("分享"), tr("分享链接是加密的吗？"),
        tr("当前版本以本地图片/Markdown/系统分享为主；加密链接属于后续可选能力，尚未默认开启。"),
    ),
    HelpArticle(
        "settings-1", tr("设置与外观"), tr("如何切换深色模式？"),
        tr("「设置 → 外观」可选浅色/深色/跟随系统。移动端字号可在「字体大小」里 7 档调整，或跟随系统。"),
    ),
    HelpArticle(
        "settings-2", tr("设置与外观"), tr("支持哪些语言？"),
        tr("简体中文与 English，默认跟随系统。切换后界面文案即时生效。"),
    ),
    HelpArticle(
        "settings-3", tr("设置与外观"), tr("震动反馈可以关吗？"),
        tr("可以。「设置 → 震动反馈」关闭后，发送、切换、成功/错误等语义震动不再触发。"),
    ),
    HelpArticle(
        "update-1", tr("设置与外观"), tr("如何检查更新？"),
        tr("正式版会在启动后自动检查更新，无需手动操作；发现新版本会弹出提示，可选择稍后、跳过该版本，或直接下载安装。跳过只对当前版本生效，发布更新的版本后会重新提示。") +
            tr("也可以随时在「设置 → 检查更新」手动检查；已是最新版本时会提示「当前已是最新版本」。应用内下载完成后会校验安装包，再交给系统安装器。"),
    ),
    HelpArticle(
        "privacy-1", tr("隐私与安全"), tr("我的对话会被上传吗？"),
        tr("对话只在你发请求时发送给官方 API；应用本身没有后端，不做统计上报。会话历史、附件、设置都保存在本机。"),
    ),
    HelpArticle(
        "privacy-2", tr("隐私与安全"), tr("API Key 会出现在归档或分享里吗？"),
        tr("不会。归档只包含会话与图片；分享图/Markdown 不含 Key；设置与 Key 都不进入导出。"),
    ),
    HelpArticle(
        "privacy-3", tr("隐私与安全"), tr("清除应用数据会怎样？"),
        tr("会删除本地会话、附件、设置与加密 Key（Android 还会使 Keystore 密钥失效）。操作前请先导出备份。"),
    ),
    HelpArticle(
        "privacy-4", tr("隐私与安全"), tr("未成年人模式会限制什么？"),
        tr("本地模式，按出生年月判定：未满 18 周岁自动开启。开启后：每日 20:00–6:00 暂停使用；智能搜索不可用；隐藏实时语音通话入口；关闭自动朗读（手动朗读仍可用）。它不做内容过滤，内容安全仍由服务端审核负责。"),
    ),
    HelpArticle(
        "limit-1", tr("已知限制"), tr("为什么有些公式/图表显示为代码？"),
        tr("App 端已支持常用 LaTeX 公式；复杂公式或 Mermaid 图表可能仍以代码块显示。Web 端支持 KaTeX 与 Mermaid。"),
    ),
    HelpArticle(
        "limit-2", tr("已知限制"), tr("这是官方应用吗？"),
        tr("不是。本项目是基于官方开源示例的非官方客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。"),
    ),
    HelpArticle(
        "limit-3", tr("已知限制"), tr("遇到问题如何反馈？"),
        tr("点击本页底部「提交反馈」，会打开 GitHub Issues；请附上复现步骤、系统版本与错误提示，不要粘贴 API Key 或完整对话内容。"),
    ),
)

@Composable
fun HelpScreen(onClose: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HELP_CATEGORIES.first()) }
    var openArticle by remember { mutableStateOf<HelpArticle?>(null) }
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current

    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val hscale = io.github.citynanflower.deepseekchat.ui.LocalFontScale.current
    // 二级说明页：系统返回键先回帮助列表，不直接退出帮助中心
    androidx.activity.compose.BackHandler(enabled = openArticle != null) { openArticle = null }
    val listScroll = rememberScrollState()
    val articleScroll = rememberScrollState()
    val scrolled = if (openArticle != null) articleScroll.value > 2 else listScroll.value > 2
    val dividerAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "help-divider",
    )
    Column(
        Modifier
            .fillMaxSize()
            .background(if (isDark) androidx.compose.ui.graphics.Color(0xFF151517) else androidx.compose.ui.graphics.Color(0xFFF8F8F8))
    ) {
        // 与设置页完全同构顶栏：44dp、32dp 圆返回（灰底）、居中标题 16sp W500、下拉浅灰细线
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(if (isDark) androidx.compose.ui.graphics.Color(0xFF151517) else androidx.compose.ui.graphics.Color(0xFFF8F8F8))
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.hover)
                        .clickable { if (openArticle != null) openArticle = null else onClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(DsIcons.chevronLeft, contentDescription = tr("返回"), tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                }
                Text(
                    if (openArticle != null) openArticle!!.category else tr("帮助与反馈"),
                    fontSize = (16 * hscale).sp,
                    lineHeight = (24 * hscale).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.sp,
                    color = colors.textPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                )
                Spacer(Modifier.width(42.dp))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(
                        (if (isDark) androidx.compose.ui.graphics.Color(0xFF353638) else androidx.compose.ui.graphics.Color(0xFFF0F0F0))
                            .copy(alpha = dividerAlpha)
                    )
            )
        }
        if (openArticle != null) {
            ArticleDetail(openArticle!!, Modifier.weight(1f), articleScroll)
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(listScroll)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WhaleMark(size = 32.dp, still = true, tint = colors.brand)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(tr("帮助与反馈"), fontSize = (16 * hscale).sp, lineHeight = (24 * hscale).sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                        Text(
                            tr("按功能分类整理；找不到答案可提交反馈"),
                            fontSize = (13 * hscale).sp,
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
                                    Text(tr("搜索问题"), style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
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
                    HELP_CATEGORIES.forEach { item ->
                        FilterChip(item, category == item) { category = item }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val filtered = HELP_ARTICLES.filter { article ->
                    val localizedQuestion = io.github.citynanflower.deepseekchat.ui.i18n.tr(article.question)
                    val localizedAnswer = io.github.citynanflower.deepseekchat.ui.i18n.trBlock(article.answer)
                    helpCategoryOf(article) == category &&
                        (query.isBlank() || article.question.contains(query, ignoreCase = true) ||
                            article.answer.contains(query, ignoreCase = true) ||
                            localizedQuestion.contains(query, ignoreCase = true) ||
                            localizedAnswer.contains(query, ignoreCase = true))
                }
                if (category != tr("意见反馈") && filtered.isEmpty()) {
                    Text(
                        tr("未找到相关问题，试试提交反馈。"),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else if (category != tr("意见反馈")) {
                    // 官方 FAQ 窄屏：扁平问题列表 + 分隔线 + 右箭头，不再使用分组卡片
                    Column(Modifier.fillMaxWidth()) {
                        filtered.forEachIndexed { idx, article ->
                            if (idx > 0) {
                                Box(Modifier.fillMaxWidth().height(0.5.dp).background(if (isDark) androidx.compose.ui.graphics.Color(0xFF353638) else androidx.compose.ui.graphics.Color(0xFFF0F0F0)))
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { openArticle = article }
                                    .padding(vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    article.question,
                                    fontSize = (16 * hscale).sp,
                                    lineHeight = (24 * hscale).sp,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    DsIcons.chevronRight,
                                    contentDescription = null,
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                if (category == tr("意见反馈")) {
                Spacer(Modifier.height(20.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) androidx.compose.ui.graphics.Color(0xFF212123) else androidx.compose.ui.graphics.Color.White)
                        .padding(16.dp)
                ) {
                    Text(tr("仍未解决？"), fontSize = (16 * hscale).sp, lineHeight = (24 * hscale).sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("提交到 GitHub Issues；请附复现步骤与系统版本，不要粘贴 API Key 或完整对话。"),
                        fontSize = (13 * hscale).sp,
                        lineHeight = (20 * hscale).sp,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr("提交反馈"),
                            fontSize = (14 * hscale).sp,
                            color = colors.brand,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            modifier = Modifier.clickable {
                                runCatching {
                                    uriHandler.openUri("https://github.com/citynanflower/deepseek-chatbot/issues/new/choose")
                                }
                            },
                        )
                        Text(
                            tr("复制设备信息"),
                            fontSize = (14 * hscale).sp,
                            color = colors.brand,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            modifier = Modifier.clickable {
                                clipboard.setText(
                                    AnnotatedString(
                                        "App: ChatBot for DeepSeek Android ${io.github.citynanflower.deepseekchat.BuildConfig.VERSION_NAME}\n" +
                                            "System: Android ${android.os.Build.VERSION.RELEASE}\n" +
                                            "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
                                    )
                                )
                            },
                        )
                    }
                }
                }
                // 底部蓝色「意见反馈」胶囊（官方 FAQ 同款），切到反馈 tab
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.brand)
                            .clickable { category = tr("意见反馈") }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            DsIcons.edit,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            tr("意见反馈"),
                            fontSize = (14 * hscale).sp,
                            lineHeight = (20 * hscale).sp,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun ArticleDetail(article: HelpArticle, modifier: Modifier, scroll: androidx.compose.foundation.ScrollState = rememberScrollState()) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        SoftChip(helpCategoryOf(article), colors.brand)
        Spacer(Modifier.height(10.dp))
        Text(
            article.question,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))
        MarkdownText(io.github.citynanflower.deepseekchat.ui.i18n.trBlock(article.answer))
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
