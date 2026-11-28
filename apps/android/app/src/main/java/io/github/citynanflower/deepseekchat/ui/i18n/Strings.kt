package io.github.citynanflower.deepseekchat.ui.i18n

import androidx.compose.runtime.compositionLocalOf

/** 是否使用英文界面（settings.locale == en-US，或 system 且系统语言为英文）。 */
val LocalEnglish = compositionLocalOf { false }

/**
 * 全局语言开关：非 Composable 的文案也能翻译；语言变化时整棵界面因 state 变化重组。
 * current 为语言代码（zh / en / 未来的 ja…）；新增语言只需在 LanguageTables 注册词表。
 */
object AppLanguage {
    @Volatile
    var current: String = "zh"

    /** 兼容旧调用点：是否英文界面。 */
    val english: Boolean
        get() = current == "en"
}

/**
 * 语言词表注册表：语言代码 -> 中文 key 到该语言的 Map。
 * 新增语言：在 StringsExtra.kt 新建一个与 EN_EXTRA 同构的 Map，注册到 tables 即可，
 * 设置页的语言选项会自动出现（names 可选，仅用于显示语言自称）。
 */
object LanguageTables {
    /** 已注册语言词表；en 的 EN_CORE 由 translate() 优先查询（Core 优先于 Extra）。 */
    val tables: MutableMap<String, Map<String, String>> = mutableMapOf(
        "en" to EN_EXTRA,
    )

    /** 语言代码 -> 语言自称（语言选项显示用；未登记时回退语言代码）。 */
    val names: MutableMap<String, String> = linkedMapOf(
        "zh" to "中文 (简体中文)",
        "en" to "English",
    )

    /** 语言代码 -> 设置里保存的 locale 值。 */
    fun localeFor(lang: String): String = when (lang) {
        "zh" -> "zh-CN"
        "en" -> "en-US"
        else -> lang
    }

    /**
     * 设置页语言选项（不含「跟随系统」）：locale 值 to 显示名。
     * 只要在 tables 注册了词表，选项就会自动出现；names 仅用于美化显示名。
     */
    fun options(): List<Pair<String, String>> {
        val langs = LinkedHashSet<String>()
        langs.addAll(names.keys)
        langs.addAll(tables.keys)
        return langs.map { lang -> localeFor(lang) to (names[lang] ?: lang) }
    }

    /** 查词表：en 先查 EN_CORE，再查注册表；其他语言查注册表。 */
    fun translate(lang: String, zh: String): String? {
        if (lang == "en") EN_CORE[zh]?.let { return it }
        return tables[lang]?.get(zh)
    }
}

/**
 * 界面系统文案翻译：源文案为中文。
 * 顺序：中文界面直接返回 → 显式 en → 当前语言词表 → 英文动态规则 → 原文（便于其他语言渐进翻译）。
 * 用户内容（消息、会话标题、预设正文等）不会出现在词表里，保持原样。
 */
fun tr(zh: String, en: String? = null): String {
    val lang = AppLanguage.current
    if (lang == "zh") return zh
    if (en != null) return en
    LanguageTables.translate(lang, zh)?.let { return it }
    if (lang == "en") return dynamicTranslate(zh)
    return zh
}

/** 多行文本（帮助文章等）逐行翻译：保留原有换行与 Markdown 结构。 */
fun trBlock(text: String): String {
    val lang = AppLanguage.current
    if (lang == "zh") return text
    return text.split('\n').joinToString("\n") { line ->
        if (line.isBlank()) {
            line
        } else {
            LanguageTables.translate(lang, line) ?: if (lang == "en") dynamicTranslate(line) else line
        }
    }
}

/** 非 Composable 场景：english 由调用方传入。 */
fun trStatic(zh: String, english: Boolean, en: String? = null): String {
    if (!english) return zh
    return en ?: LanguageTables.translate("en", zh) ?: dynamicTranslate(zh)
}

private val ROUNDS_PREFIX = Regex("^(\\d+) / (\\d+) 轮进入请求$")
private val LAST_USAGE = Regex("^上一轮：输入 (\\d+)（缓存命中 (\\d+)）· 输出 (\\d+) · 合计 (\\d+) tok$")
private val DROPPED = Regex("^已裁掉最旧的 (\\d+) 轮（约 (\\d+) tokens 未发送）$")
private val SYSTEM_MEMORY = Regex("^系统与记忆 (\\d+) · 对话 (\\d+) · 输出预留 (\\d+)$")
private val CONTENT_TOKENS = Regex("^约 (\\d+) / (\\d+) tokens · 占用 (\\d+)%$")
private val THOUGHT_FOR = Regex("^已思考（用时 (\\d+) 秒）$")
private val FOUND_PAGES = Regex("^搜索到 (\\d+) 个网页$")
private val BROWSED_PAGES = Regex("^已浏览 (\\d+) 个页面$")
private val PAGES = Regex("^(\\d+) 个网页$")
private val SELECTED = Regex("^已选择 (\\d+) 个对话$")
private val SELECTED_GROUPS = Regex("^已选 (\\d+) 组$")
private val VERSION = Regex("^(\\d+)/(\\d+)$")
private val OCCUPIED = Regex("^占用 (\\d+)%$")
private val CACHED = Regex("^命中 (\\d+)%$")
private val PICKED = Regex("^已选 (\\d+) 项$")
private val IMPORT_CONFIRM = Regex("^将导入「(.+)」，与当前对话合并，是否继续？$")
private val IMPORTED_MERGED = Regex("^已导入 (\\d+) 个会话（与本地合并）$")
private val LATEST = Regex("^最新版本：(.+)$")
private val DELETE_PRESET = Regex("^确定删除预设「(.+)」？删除后不影响已有会话。$")
private val SWITCHED = Regex("^已切换到「(.+)」$")
private val DELETE_MANY = Regex("^删除后，所选 (\\d+) 个对话及其中上传的文件将不可恢复。确认删除吗？$")
private val MODEL_LINE = Regex("^模型：(.+)$")
private val REASON_LINE = Regex("^原因：(.+)$")
private val NOTE_LINE = Regex("^补充：(.+)$")
private val EXPORTED_N = Regex("^已导出 (\\d+) 个会话（Portable v3，含图片）$")
private val MAX_FILES = Regex("^上传文件最多支持 (\\d+) 个$")
private val MAX_MB = Regex("^单个文件最大 (\\d+) MB$")
private val INVALID_KEY = Regex("^API Key 无效，请检查后重试：(.+)$")
private val EXPORT_FAILED = Regex("^导出失败：(.+)$")
private val IMPORT_FAILED = Regex("^导入失败：(.+)$")
private val IMPORTED_N = Regex("^已导入 (\\d+) 个会话$")
private val SELECTED_TURNS = Regex("^已选择 (\\d+) 组对话$")
private val CONTEXT_USED = Regex("^上下文已占用 (\\d+)%$")
private val USAGE_OCCUPIED = Regex("^上下文占用 (\\d+)%$")

private val ACTIVE_BUDGET = Regex("^当前生效：(.+)$")
private val USED_LIMIT = Regex("^([≈]?)已用 (.+) · 上限 (.+)$")
private val DROPPED_ROUNDS = Regex("^共 (\\d+) 轮，已裁掉最旧 (\\d+) 轮（约 (.+) tokens 未发送）$")
private val NEED_ROUNDS = Regex("^还需 (\\d+) 轮$")
private val CHAR_COUNT = Regex("^(\\d+) 字$")
private val COOLDOWN_MIN = Regex("^(\\d+) 分 (\\d+) 秒后可整理$")
private val COOLDOWN_SEC = Regex("^(\\d+) 秒后可整理$")
private val MIN_AGO = Regex("^(\\d+) 分钟前$")
private val HOUR_AGO = Regex("^(\\d+) 小时前$")
private val DAY_AGO = Regex("^(\\d+) 天前$")
private val GROUP_COUNT = Regex("^(\\d+) 组$")
private val PAGE_INDEX = Regex("^第 (\\d+) 页$")
private val REGEN_COST = Regex("^其中重新生成 ¥(.+)$")
private val CUSTOM_LIMIT = Regex("^上限 (\\d+)K tokens（服务端硬窗口 1M）$")
private val INPUT_OVER_1M = Regex("^输入约 (.+)K tokens，超过服务端 1M 窗口；请开启「上下文与记忆」或减少历史后再发送$")
private val DOC_OVER_1M = Regex("^文档解析后约 (.+)K tokens，加上当前上下文会超过 1M 窗口$")

private fun dynamicTranslate(zh: String): String {
    ROUNDS_PREFIX.matchEntire(zh)?.let { m ->
        return "${m.groupValues[1]} / ${m.groupValues[2]} rounds in request"
    }
    LAST_USAGE.matchEntire(zh)?.let { m ->
        return "Last turn: input ${m.groupValues[1]} (cache ${m.groupValues[2]}) · output ${m.groupValues[3]} · total ${m.groupValues[4]} tok"
    }
    DROPPED.matchEntire(zh)?.let { m ->
        return "Dropped oldest ${m.groupValues[1]} rounds (~${m.groupValues[2]} tokens not sent)"
    }
    SYSTEM_MEMORY.matchEntire(zh)?.let { m ->
        return "System & memory ${m.groupValues[1]} · chat ${m.groupValues[2]} · output reserve ${m.groupValues[3]}"
    }
    CONTENT_TOKENS.matchEntire(zh)?.let { m ->
        return "~${m.groupValues[1]} / ${m.groupValues[2]} tokens · ${m.groupValues[3]}% used"
    }
    THOUGHT_FOR.matchEntire(zh)?.let { return "Thought for ${it.groupValues[1]}s" }
    FOUND_PAGES.matchEntire(zh)?.let { return "Found ${it.groupValues[1]} pages" }
    BROWSED_PAGES.matchEntire(zh)?.let { return "Browsed ${it.groupValues[1]} pages" }
    PAGES.matchEntire(zh)?.let { return "${it.groupValues[1]} pages" }
    SELECTED.matchEntire(zh)?.let { return "Selected ${it.groupValues[1]}" }
    SELECTED_GROUPS.matchEntire(zh)?.let {
        val n = it.groupValues[1]
        return if (n == "1") "Selected 1 group" else "Selected $n groups"
    }
    SELECTED_TURNS.matchEntire(zh)?.let {
        val n = it.groupValues[1]
        return if (n == "1") "1 chat selected" else "$n chats selected"
    }
    CONTEXT_USED.matchEntire(zh)?.let {
        return "Context used ${it.groupValues[1]}%"
    }
    USAGE_OCCUPIED.matchEntire(zh)?.let {
        return "Context used ${it.groupValues[1]}%"
    }
    OCCUPIED.matchEntire(zh)?.let { return "${it.groupValues[1]}% used" }
    CACHED.matchEntire(zh)?.let { return "${it.groupValues[1]}% cached" }
    PICKED.matchEntire(zh)?.let { return "${it.groupValues[1]} selected" }
    IMPORT_CONFIRM.matchEntire(zh)?.let {
        return "Import “${it.groupValues[1]}”? It merges into your current chats."
    }
    IMPORTED_MERGED.matchEntire(zh)?.let { return "Imported ${it.groupValues[1]} chats (merged)" }
    LATEST.matchEntire(zh)?.let { return "Latest version: ${it.groupValues[1]}" }
    DELETE_PRESET.matchEntire(zh)?.let {
        return "Delete preset “${it.groupValues[1]}”? Existing chats are unaffected."
    }
    SWITCHED.matchEntire(zh)?.let {
        val label = it.groupValues[1]
        val localized = LanguageTables.translate("en", label) ?: label
        return "Switched to “$localized”"
    }
    DELETE_MANY.matchEntire(zh)?.let {
        return "This deletes ${it.groupValues[1]} chats and their files permanently. Continue?"
    }
    MODEL_LINE.matchEntire(zh)?.let { return "Model: ${it.groupValues[1]}" }
    REASON_LINE.matchEntire(zh)?.let { return "Reason: ${it.groupValues[1]}" }
    NOTE_LINE.matchEntire(zh)?.let { return "Note: ${it.groupValues[1]}" }
    EXPORTED_N.matchEntire(zh)?.let { return "Exported ${it.groupValues[1]} chats (Portable v3, with images)" }
    MAX_FILES.matchEntire(zh)?.let { return "Up to ${it.groupValues[1]} files" }
    MAX_MB.matchEntire(zh)?.let { return "Max ${it.groupValues[1]} MB per file" }
    INVALID_KEY.matchEntire(zh)?.let { return "Invalid API key. Check and retry: ${it.groupValues[1]}" }
    EXPORT_FAILED.matchEntire(zh)?.let { return "Export failed: ${it.groupValues[1]}" }
    IMPORT_FAILED.matchEntire(zh)?.let { return "Import failed: ${it.groupValues[1]}" }
    IMPORTED_N.matchEntire(zh)?.let { return "Imported ${it.groupValues[1]} chats" }
    ACTIVE_BUDGET.matchEntire(zh)?.let { return "Active: ${it.groupValues[1]}" }
    USED_LIMIT.matchEntire(zh)?.let {
        return "${it.groupValues[1]}Used ${it.groupValues[2]} · limit ${it.groupValues[3]}"
    }
    DROPPED_ROUNDS.matchEntire(zh)?.let {
        return "${it.groupValues[1]} rounds, dropped oldest ${it.groupValues[2]} (~${it.groupValues[3]} tokens not sent)"
    }
    NEED_ROUNDS.matchEntire(zh)?.let { return "${it.groupValues[1]} more rounds" }
    CHAR_COUNT.matchEntire(zh)?.let { return "${it.groupValues[1]} chars" }
    COOLDOWN_MIN.matchEntire(zh)?.let {
        return "${it.groupValues[1]}m ${it.groupValues[2]}s until next compact"
    }
    COOLDOWN_SEC.matchEntire(zh)?.let { return "${it.groupValues[1]}s until next compact" }
    MIN_AGO.matchEntire(zh)?.let { return "${it.groupValues[1]} min ago" }
    HOUR_AGO.matchEntire(zh)?.let { return "${it.groupValues[1]} h ago" }
    DAY_AGO.matchEntire(zh)?.let { return "${it.groupValues[1]} d ago" }
    GROUP_COUNT.matchEntire(zh)?.let { return "${it.groupValues[1]} groups" }
    PAGE_INDEX.matchEntire(zh)?.let { return "Page ${it.groupValues[1]}" }
    REGEN_COST.matchEntire(zh)?.let { return "Includes regenerate ¥${it.groupValues[1]}" }
    CUSTOM_LIMIT.matchEntire(zh)?.let { return "Up to ${it.groupValues[1]}K tokens (1M server window)" }
    INPUT_OVER_1M.matchEntire(zh)?.let {
        return "Input ~${it.groupValues[1]}K tokens exceeds the 1M server window. Enable Context & memory or shorten the history."
    }
    DOC_OVER_1M.matchEntire(zh)?.let {
        return "Parsed document ~${it.groupValues[1]}K tokens plus current context exceeds the 1M window"
    }
    if (VERSION.matches(zh)) return zh
    return zh
}

private val EN_CORE: Map<String, String> = buildMap {
    // ---------- 欢迎页 / 输入区 ----------
    put("你好，让我们开始聊天吧", "Hello, let's start chatting")
    put("你好，有什么我能帮你的吗？", "Hello! How can I help you?")
    put("你好，我能帮什么忙吗？", "Hi! What can I do for you?")
    put("嗨！今天想聊些什么？", "Hey! What would you like to talk about?")
    put("欢迎回来，随时开始吧", "Welcome back. Ready when you are.")
    put("欢迎回来，想从哪里开始？", "Welcome back! Where shall we start?")
    put("深夜好，还在忙吗？", "Working late? I'm here if you need me.")
    put("夜深了，注意休息，也随时聊聊", "It's late — take care, and chat anytime.")
    put("早上好，我能帮什么忙吗？", "Good morning! How can I help?")
    put("下午好，我能帮什么忙吗？", "Good afternoon! How can I help?")
    put("晚上好，我能帮什么忙吗？", "Good evening! How can I help?")
    put("按住说话", "Hold to talk")
    put("松手发送，上滑取消", "Release to send, slide up to cancel")
    put("松手取消", "Release to cancel")
    put("键盘输入", "Keyboard")
    put("语音输入", "Voice input")
    put("上传文件", "Upload file")
    put("发送", "Send")
    put("停止生成", "Stop")
    put("内容由 AI 生成，请仔细甄别", "AI-generated, for reference only")
    put("修改输入", "Edit message")
    put("取消修改", "Cancel editing")
    put("深度思考", "DeepThink")
    put("智能搜索", "Search")
    put("预设", "Preset")
    put("体裁", "Genre")
    put("温度", "Temp")
    put("不预设", "None")
    put("轮次", "Rounds")
    put("会话统计", "Session stats")
    put("轮", "r")
    put("当前分支合计", "Current branch total")
    put("总金额已含重新生成等未采用回答；上方明细仅统计当前分支。", "Total includes regenerated/discarded answers; the breakdown above covers the current branch only.")
    put("上下文", "Context")
    put("缓存", "Cache")
    put("思考中…", "Thinking…")
    put("正在思考…", "Thinking…")
    put("正在思考", "Thinking")
    put("正在搜索…", "Searching…")
    put("正在搜索网页", "Searching the web")
    put("正在浏览网页", "Browsing the web")
    put("正在聆听", "Listening")
    put("正在识别", "Transcribing")
    put("正在说话", "Speaking")
    put("已思考", "Thought")
    put("搜索中…", "Searching…")
    put("联网搜索暂不可用", "Search is temporarily unavailable")
    put("未搜索到合适内容", "No suitable results found")
    put("正在浏览网页…", "Browsing…")
    put("浏览网页失败", "Browsing failed")
    put("浏览的网页", "Pages browsed")
    put("搜索结果", "Search results")
    put("回到底部", "Back to bottom")
    put("收起思考过程", "Collapse thinking")

    // ---------- 消息操作 / 反馈 ----------
    put("复制", "Copy")
    put("全选", "Select all")
    put("取消全选", "Deselect all")
    put("分享", "Share")
    put("分享摘录", "Share excerpt")
    put("选择文本", "Select text")
    put("修改", "Edit")
    put("重新生成", "Regenerate")
    put("继续生成", "Continue")
    put("朗读", "Read aloud")
    put("喜欢", "Like")
    put("取消喜欢", "Unlike")
    put("不喜欢", "Dislike")
    put("取消不喜欢", "Remove dislike")
    put("上一个版本", "Previous version")
    put("下一个版本", "Next version")
    put("上一个提问版本", "Previous question")
    put("下一个提问版本", "Next question")
    put("展开", "Expand")
    put("收起", "Collapse")
    put("已复制", "Copied")
    put("复制代码", "Copy code")
    put("反馈", "Feedback")
    put("提交", "Submit")
    put("补充说明（可选）", "Additional details (optional)")
    put("有害/不安全", "Harmful/unsafe")
    put("事实错误", "Factually wrong")
    put("没有帮助", "Not helpful")
    put("其他", "Other")
    put("取消", "Cancel")
    put("关闭", "Close")
    put("编辑", "Edit")
    put("保存", "Save")
    put("确定", "OK")
    put("确认", "Confirm")
    put("删除", "Delete")
    put("移除", "Remove")
    put("上传失败，点击重试", "Upload failed, tap to retry")
    put("上传失败", "Upload failed")
    put("回答由 AI 生成，仅供参考", "AI-generated, for reference only")
    put("代码", "Code")
    put("渐变", "Gradient")

    // ---------- 侧栏 ----------
    put("开启新对话", "New chat")
    put("新对话", "New chat")
    put("发起新会话", "New chat")
    put("打开边栏", "Open sidebar")
    put("搜索对话", "Search chats")
    put("搜索会话", "Search chats")
    put("搜索对话内容...", "Search chats...")
    put("输入关键词，搜索所有对话内容", "Type a keyword to search all chats")
    put("未找到匹配的对话", "No matching chats")
    put("没有匹配的会话", "No matching chats")
    put("暂无对话", "No chats yet")
    put("还没有历史对话", "No chats yet")
    put("置顶", "Pinned")
    put("今天", "Today")
    put("昨天", "Yesterday")
    put("7 天内", "Previous 7 days")
    put("30 天内", "Previous 30 days")
    put("多选", "Select")
    put("选择对话", "Select chats")
    put("全选对话", "Select all")
    put("完成", "Done")
    put("取消置顶", "Unpin")
    put("重命名", "Rename")
    put("导出", "Export")
    put("批量导出", "Export selected")
    put("批量删除", "Delete selected")
    put("批量操作", "Batch actions")
    put("设置", "Settings")
    put("帮助与反馈", "Help & feedback")
    put("用户", "User")
    put("会话操作", "Chat actions")
    put("更多", "More")
    put("返回", "Back")
    put("清除", "Clear")

    // ---------- 设置：导航与通用 ----------
    put("账号", "Account")
    put("账号管理", "Account")
    put("数据管理", "Data")
    put("应用", "App")
    put("语音", "Voice")
    put("开发者工具", "Developer")
    put("关于", "About")
    put("头像", "Avatar")
    put("用户名", "Username")
    put("未设置", "Not set")
    put("更多账号信息", "More account info")
    put("前往", "Open")
    put("未成年人模式", "Minor mode")
    put("已开启", "On")
    put("已关闭", "Off")
    put("API Key 管理", "API key")
    put("API Key", "API key")
    put("请输入 API Key", "Enter API key")
    put("语言", "Language")
    put("外观", "Appearance")
    put("字体大小", "Font size")
    put("个性化", "Personalization")
    put("位置信息", "Location")
    put("震动反馈", "Haptics")
    put("跟随系统", "System")
    put("系统", "System")
    put("中文 (简体中文)", "Chinese (Simplified)")
    put("浅色", "Light")
    put("深色", "Dark")
    put("导入对话", "Import chats")
    put("导入历史对话", "Import chats")
    put("导出全部对话", "Export all chats")
    put("清空全部对话", "Clear all chats")
    put("导出历史对话", "Export chats")
    put("导出全部", "Export all")
    put("导出所选", "Export selected")
    put("我分享过的对话", "Chats I shared")
    put("还没有分享过的对话", "No shared chats yet")
    put("删除所有历史对话", "Delete all chats")
    put("服务协议", "Terms of service")
    put("用户协议", "User agreement")
    put("隐私政策", "Privacy policy")
    put("第三方信息共享清单", "Third-party sharing")
    put("个人信息收集清单", "Personal data collected")
    put("应用权限", "App permissions")
    put("版本", "Version")
    put("检查更新", "Check for updates")
    put("当前已是最新版本", "You're up to date")
    put("发现新版本", "New version available")
    put("前往下载", "Download")
    put("前往反馈", "Send feedback")
    put("本次更新包含稳定性改进与界面细节优化。", "This update improves stability and UI details.")
    put("帮助中心", "Help center")
    put("新手指南", "Getting started")
    put("常见问题", "FAQ")
    put("联系客服", "Contact support")
    put("长期记忆", "Long-term memory")
    put("整理上下文", "Compact context")
    put("清除记忆", "Clear memory")
    put("清除长期记忆", "Clear long-term memory")
    put("删除当前对话的长期记忆摘要，原始历史消息不受影响。", "Delete the long-term memory summary for this chat. Original messages are kept.")
    put("摘要最近历史并合并进长期记忆，会消耗少量 token", "Summarize recent history into long-term memory (uses a few tokens)")
    put("尚未整理。整理后会把较早的对话压缩成摘要，跨会话保留要点；原始消息不会删除。", "Not organized yet. Older turns can be compressed into a summary; original messages are kept.")
    put("预设管理", "Presets")
    put("新建预设", "New preset")
    put("预设名称", "Preset name")
    put("预设描述", "Preset description")
    put("内置", "Built-in")
    put("删除预设", "Delete preset")
    put("编辑预设", "Edit preset")
    put("描述 AI 的人设、写作风格与禁忌……", "Describe the AI persona, writing style and constraints…")
    put("内置「大肥鱼」+ 自建创作预设", "Built-in “Big Fat Fish” + custom presets")
    put("复制 Markdown", "Copy Markdown")
    put("分享对话", "Share chat")
    put("分享回答", "Share answer")
    put("分享长图", "Share image")
    put("分享文本", "Share text")
    put("复制回答", "Copy answer")
    put("重命名对话", "Rename chat")
    put("永久删除对话", "Delete chat permanently")
    put("删除后，该对话及其中上传的文件将不可恢复。确认删除吗？", "This chat and its uploaded files will be deleted permanently. Continue?")
    put("删除全部历史对话？", "Delete all chats?")
    put("删除后，历史对话、本地附件及未发送的草稿都将被清空且无法找回。", "All chats, local attachments and unsent drafts will be deleted and cannot be recovered.")
    put("确认导入", "Import")
    put("确认导入历史对话？", "Import chats?")
    put("导入会覆盖全部本地对话和附件；导出为 Portable v3 ZIP，不含 API Key。", "Import replaces all local chats and attachments; exports are Portable v3 ZIP without your API key.")
    put("导入会与本地对话合并；导出为 Portable v3 ZIP，不含 API Key。", "Import merges into your local chats; exports are Portable v3 ZIP without your API key.")
    put("余额", "Balance")
    put("查询用量", "Usage")
    put("充值", "Top up")
    put("查询中…", "Checking…")
    put("余额已更新", "Balance updated")
    put("余额读取失败，请稍后再试", "Unable to load balance. Try again later.")
    put("账号暂不可用，请前往开放平台检查余额或账号状态", "Account unavailable. Check balance/status on the official platform.")
    put("填入 API Key 后可查询余额与账号可用性", "Add an API key to check balance and account status")
    put("修改 API Key", "Change API key")
    put("修改用户名", "Change username")
    put("输入用户名", "Enter username")
    put("更换头像", "Change avatar")
    put("裁剪头像", "Crop avatar")
    put("双指缩放、拖动调整位置", "Pinch to zoom, drag to reposition")
    put("无法读取图片", "Unable to read image")
    put("选择省份", "Select province")
    put("选择城市", "Select city")
    put("选择你的出生年月，验证是否进入未成年人模式", "Select your birth date to check minor mode")
    put("修改你的出生年月，验证是否进入未成年人模式", "Change your birth date to check minor mode")
    put("选择你的默认模式", "Choose your default mode")
    put("请选择", "Select")
    put("省份", "Province")
    put("城市", "City")
    put("年", "Year")
    put("月", "Month")
    put("当前", "Current")
    put("标准", "Standard")
    put("强化", "Enhanced")
    put("自由", "Free")
    put("小说", "Novel")
    put("散文", "Essay")
    put("诗歌", "Poetry")
    put("剧本", "Script")
    put("文案", "Copywriting")
    put("预览文字大小", "Preview text size")
    put("你可以拖动滑块来调整字体大小。", "Drag the slider to adjust text size.")
    put("思考内容自动折叠", "Auto-collapse thinking")
    put("开启后，思考结束后将自动折叠思考内容", "Collapse thinking automatically when the answer starts")
    put("开启模式选择", "Show mode selector")
    put("自动整理记忆", "Auto-organize memory")
    put("启用上下文与记忆", "Enable context & memory")
    put("上下文占用", "Context usage")
    put("上下文与记忆", "Context & memory")
    put("预算档位", "Budget tier")
    put("占用", "Usage")
    put("记忆", "Memory")
    put("跟随模式", "Follow mode")
    put("极速 128K · 专家/创作 256K", "Fast 128K · Expert/Create 256K")
    put("开启后生效", "Takes effect when enabled")
    put("立即整理", "Organize now")
    put("系统与记忆", "System & memory")
    put("工具定义", "Tool definitions")
    put("对话", "Chat")
    put("输出预留", "Output reserve")
    put("自动整理已开启", "Auto-organize is on")
    put("自动整理已关闭", "Auto-organize is off")
    put("整理会产生一次摘要请求并计入消耗。", "Organizing sends one summary request and counts toward usage.")
    put("生成中，暂时不能整理。", "Cannot organize while generating.")
    put("基于上一轮实测 + 本轮新增估算", "Based on last round usage + new messages")
    put("本地估算（尚无服务端用量）", "Local estimate (no server usage yet)")
    put("当前对话", "Current chat")
    put("开启上下文与记忆后，这里会显示当前对话的占用与裁剪情况", "Enable context & memory to see usage and trimming here")
    put("显示每条回答的 token 消耗与输入框上方的占用信息；开启预算裁剪和长期记忆注入。", "Show token usage per reply and context cards above the input; enables budget trimming and memory injection.")
    put("已关闭：按完整历史发送，不注入长期记忆，也不显示 token 信息。", "Off: send full history, no memory injection, no token info.")
    put("token 为字符近似估算，以服务端返回的 usage 为准。", "Tokens are approximate; rely on the server-reported usage.")
    put("朗读音色", "Read-aloud voice")
    put("暗潮（男声）", "Tide (male)")
    put("海星（女声）", "Stella (female)")
    put("暗潮", "Tide")
    put("海星", "Stella")
    put("低沉浑厚", "Deep and warm")
    put("俏皮甜美", "Bright and sweet")
    put("仅用于智能搜索的地域提示，不会上传位置。", "Used only as a region hint for web search; never uploaded.")
    put("API Key 仅保存在本机（可随时删除），不进日志、埋点、崩溃上报或归档分享。", "Your API key stays on this device and is never logged, tracked, reported or shared.")

    // ---------- 首启 / 引导 ----------
    put("欢迎使用 ChatBot for DeepSeek", "Welcome to ChatBot for DeepSeek")
    put("填入 API Key 开始使用", "Enter your API key to begin")
    put("输入 API Key", "Enter API key")
    put("获取 API Key", "Get an API key")
    put("开始使用", "Get started")
    put("开始对话", "Start chatting")
    put("本地存储 · 直连开放平台", "Stored locally · Direct API access")
    put("会话与设置只保存在本机，使用你自己的 API Key 按量计费，不受官方日常配额限制。", "Chats and settings stay on this device. Your own API key is billed per use, without official daily quotas.")
    put("Key 仅加密保存在本机，用于直连 DeepSeek 开放平台（按量计费）。", "Your key is encrypted on this device and used to call the DeepSeek platform directly (pay-as-you-go).")
    put("AI 可能出错", "AI can make mistakes")
    put("内容由 AI 生成，医学、法律、金融等专业领域不代表专家建议，请自行甄别。", "AI-generated content is not professional advice in medical, legal or financial fields. Verify independently.")
    put("我已阅读并同意", "I have read and agree to the")
    put("和", "and")
    put("《服务协议》", "Terms of Service")
    put("《隐私政策》", "Privacy Policy")

    // ---------- 语音通话 ----------
    put("语音通话", "Voice call")
    put("结束通话", "End call")
    put("关闭麦克风", "Mute")
    put("打开麦克风", "Unmute")
    put("通话设置", "Call settings")
    put("文字模式", "Text mode")
    put("语音模式", "Voice mode")
    put("选择情景", "Scenario")
    put("点击麦克风开始", "Tap the mic to start")
    put("轻点麦克风开始通话；回答会自动朗读", "Tap the mic to start; answers are read aloud")
    put("你可以直接说话，我会在这里显示内容", "Just speak — I'll show the text here")
    put("通话内容会显示在这里", "The conversation will appear here")
    put("通话中按需联网（仅极速模式）", "Web search on demand (Fast mode only)")
    put("当前模式不支持联网搜索", "Web search is not available in this mode")
    put("语音通话固定关闭深度思考，优先降低首字延迟", "Voice calls always disable DeepThink to reduce latency")
    put("你", "You")
    put("字", "Text")
    put("已开启自动朗读", "Auto read-aloud on")
    put("已关闭自动朗读", "Auto read-aloud off")
    put("无法使用麦克风，请在系统设置中允许访问", "Microphone unavailable. Allow access in system settings.")

    // ---------- 额度 / 用量 ----------
    put("用量显示", "Usage display")
    put("消息下方", "Under messages")
    put("按钮", "Button")
    put("本轮用量", "This turn")
    put("本轮消耗", "This turn")
    put("查看用量明细", "View usage details")
    put("查看", "View")
    put("费用", "Cost")
    put("输入", "Input")
    put("输出", "Output")
    put("高峰时段", "Peak")
    put("空闲时段", "Off-peak")
    put("累计消耗", "Cumulative")
    put("按每轮发生时的峰/闲价估算；跨时段对话逐轮计价后汇总。", "Each turn is priced at its own peak/off-peak rate, then summed.")
    put("输入 · 缓存命中", "Input · cache hit")
    put("输入 · 缓存未命中", "Input · cache miss")
    put("高峰时段金额", "Peak amount")
    put("空闲时段金额", "Off-peak amount")
    put("合计", "Total")
    put("命中", "hit")
    put("保守", "Conservative")
    put("日常", "Daily")
    put("大窗口", "Large window")
    put("token用量", "Tokens")
    put("麦克风已授权，请再次按住说话", "Microphone allowed. Hold to talk again.")
    put(
        "极速模式启用联网工具时，服务端会注入工具定义，首轮 input 因此高于专家模式；系统提示词本身两种模式相同。",
        "With web tools enabled in Fast mode, the server injects tool definitions, so the first input is larger than Expert mode; the system prompt itself is identical.",
    )
    put("缓存命中", "Cache hit")
    put("缓存未命中", "Cache miss")
    put("单价", "Unit price")
    put("用量", "Usage")
    put("金额", "Amount")
    put("元 / 百万 tokens", "CNY / 1M tokens")
    put("按「空闲时段」官方价目估算（高峰五折）", "Estimated with official off-peak rates (50% of peak)")
    put("按「高峰时段」官方价目估算", "Estimated with official peak rates")
    put("还没有可统计的用量，发送一条消息后再看", "No usage yet. Send a message first.")
    put(
        "达到窗口上限会自动压缩：优先保留最近轮次；开启「自动整理记忆」后还会把旧内容摘要成长期记忆，不会阻止继续对话。",
        "At the context limit the app compresses automatically: recent turns are kept, and with Auto-organize memory older content is summarized into long-term memory. Chatting is never blocked.",
    )
    put(
        "回答操作行额外显示额度图标，点击查看本轮用量与费用；输入框下方三卡与消息下方 token 记录保持不变。",
        "The answer action row also shows a quota icon for per-turn usage and cost; the composer cards and per-message token counts stay unchanged.",
    )
    put(
        "不显示额度图标；输入框下方显示轮次、上下文与费用三卡，消息下方显示输入/输出 token。",
        "No quota icon. The composer shows rounds, context and cost cards, and each answer shows input/output tokens.",
    )

    // ---------- 通知 ----------
    put("请先在设置中填写 API Key", "Add your API key in Settings first")
    put("请先填写 API Key", "Add your API key first")
    put("无法读取该文件", "Unable to read this file")
    put("已删除对话", "Chat deleted")
    put("已复制 Markdown", "Markdown copied")
    put("已复制回答", "Answer copied")
    put("没有可用的分享应用", "No app available to share")
    put("生成长图失败，已改为文本分享", "Image generation failed; sharing as text")
    put("已记录：喜欢", "Saved: liked")
    put("已记录：不喜欢，后续回答会参考", "Saved: disliked. Future answers will take note.")
    put("已取消反馈", "Feedback removed")
    put("反馈成功", "Feedback saved")
    put("已重新生成", "Regenerated")
    put("没有新增会话", "No new chats")
    put("已保存图片", "Image saved")
    put("已保存到相册", "Saved to gallery")
    put("保存图片失败", "Failed to save image")
    put("保存图片", "Save image")
    put("创作温度", "Create temperature")
    put("仅在创作模式（非思考请求）生效：越高越发散，0.85–1.00。", "Applies only to Create mode (non-thinking requests): higher is more creative, 0.85–1.00.")
    put("全部", "All")
    put("上传文件最多支持 50 个", "Up to 50 files")
    put("单个文件最大 32 MB", "Max 32 MB per file")
    put("单个文件最大 64 MB", "Max 64 MB per file")
    put("当前模式不支持图片附件，已取消添加", "This mode does not support images; attachment removed")

    // ---------- 分享图 / 导出 ----------
    put("〔代码块〕", "[code block]")
    put("〔图片〕", "[image]")
    put("由 ChatBot for DeepSeek 生成 · 非官方客户端", "Generated by ChatBot for DeepSeek · unofficial client")
    put("（内容较长，已截断）", "(truncated due to length)")
    put("ChatBot 对话", "DeepSeek chat")
}
