package io.github.citynanflower.deepseekchat.ui.i18n

/**
 * 长文案 / 帮助中心 / 法律说明 / 剩余短句的英文词表。
 * 与 Strings.kt 的 EN_CORE 合并使用（Core 优先）。
 *
 * 新增语言只需两步（无需改任何 UI 代码）：
 * 1. 在本文件（或新文件）新建一个与 EN_EXTRA 同构的 Map<String, String>（key 仍为中文源文案，
 *    value 为目标语言；带 %s 的模板照抄 key 的占位符顺序）；
 * 2. 在 Strings.kt 的 LanguageTables.tables 注册 "语言代码" -> 该 Map（可选：在 names 加语言自称，
 *    如 "日本語"；不加则显示语言代码）。
 * 设置页「语言」的选项由 LanguageTables.options() 自动生成；查不到的词条回退中文，便于渐进翻译。
 */
internal val EN_EXTRA: Map<String, String> = buildMap {
    // ---------- 剩余短句 ----------
    put("复制设备信息", "Copy device info")
    put("广东省 深圳市", "Shenzhen, Guangdong")
    put("未成年模式已开启", "Minor mode on")
    put("通用", "General")
    put("- **保守**：32K，适合成本敏感；", "- **Conservative**: 32K for cost-sensitive use;")
    put("- **大窗口**：128K，适合长文档/长会话，但输入 Token 费用更高。", "- **Large window**: 128K for long documents or chats, with higher input token cost.")
    put("- **日常**：64K；", "- **Daily**: 64K;")
    put("- 「重新生成」会为同一个问题创建新的回答分支，可用左右箭头切换版本；每次调用都会计费；", "- “Regenerate” creates a new answer branch for the same question; switch branches with the arrows; every call is billed;")
    put("1. 在 DeepSeek 开放平台创建 API Key。", "1. Create an API key on the DeepSeek platform.")
    put("2. 回到本应用，在「账号管理」或首次启动页填入 Key。", "2. Come back to this app and enter the key under Account or on the first-run page.")
    put("也可改成固定档：", "Or switch to a fixed tier:")
    put("首次对话、导入会话或关闭管理器时退回本地估算（界面加「≈」区分）。", "For the first turn, imported chats, or when the manager is off, a local estimate is used (marked ≈).")
    put("默认「跟随模式」：极速 128K，专家与创作 256K（长篇需要连续长窗，缓存命中价低）。", "Default “Follow mode”: 128K for Fast and 256K for Expert/Create (long-form needs a continuous window and cached input is cheap).")
    put("估算口径：输出预留按模式（极速/专家 8K，创作 64K），工具定义按约 1K tokens 计入（服务端会注入完整定义）；", "Estimate: the output reserve follows the mode (8K for Fast/Expert, 64K for Create); tool definitions count ~1K tokens (the server injects full definitions);")
    put("超大窗口", "Extra large window")
    put("拍照", "Photo")
    put("相册", "Gallery")
    put("文件", "Files")
    put("授权更多可访问图片", "Allow access to more photos")
    put("自定义", "Custom")
    put("拖动选择 16K–512K", "Drag to pick 16K–512K")
    put("自定义上下文预算", "Custom context budget")
    put("专家", "Expert")
    put("极速", "Fast")
    put("已裁掉旧轮次，按实际发送内容本地估算", "Old rounds trimmed; estimating from the content actually sent")
    put(" · 最近整理 ", " · last compacted ")
    put("刚刚", "Just now")
    put("查看全部来源", "View all sources")
    put("无法写入相册", "Couldn't save to Photos")
    put("未成年人模式：每日 20:00–6:00 不可使用", "Minor mode: unavailable 20:00–06:00")
    put("单条消息最多 20 个文档", "Up to 20 documents per message")
    put("上传超时，请重试或移除附件", "Upload timed out. Retry or remove the attachment.")
    put("文件超过服务端上限", "File exceeds the server limit")
    put("网络中断，上传失败；可重试或移除附件", "Network interrupted. Retry or remove the attachment.")
    put("无法备份原会话", "Couldn't back up the original chat")
    put("无法替换会话目录", "Couldn't replace the chat directory")
    put("创作", "Create")
    put("未成年模式已关闭", "Minor mode off")
    put("未成年人模式已开启", "Minor mode is on")
    put("每日 20:00 – 次日 6:00 暂停使用，6:00 后可继续。", "Unavailable daily from 20:00 to 06:00; available again after 06:00.")
    put("如需调整，请在可使用时进入「设置 → 账号 → 未成年人模式」重新验证出生年月。", "To change this, open Settings → Account → Minor mode during available hours and verify your birth date again.")
    put("未成年人模式会限制什么？", "What does minor mode restrict?")
    put("本地模式，按出生年月判定：未满 18 周岁自动开启。开启后：每日 20:00–6:00 暂停使用；智能搜索不可用；隐藏实时语音通话入口；关闭自动朗读（手动朗读仍可用）。它不做内容过滤，内容安全仍由服务端审核负责。", "A local-only mode based on your birth date; it turns on automatically under 18. When on: unavailable 20:00–06:00 daily; search disabled; voice-call entry hidden; auto read-aloud off (manual read-aloud still works). It does not filter content — server-side moderation still applies.")
    put("最新版本：", "Latest version: ")
    put("已在官方平台删除或重置", "Deleted or reset on the official platform")
    put("搜索问题", "Search help")
    put("未找到相关问题，试试提交反馈。", "No matching answers. Try sending feedback.")
    put("提交反馈", "Send feedback")
    put("仍未解决？", "Still stuck?")
    put("按产品特性整理；找不到答案可提交反馈", "Organized by feature. If you can't find an answer, send feedback.")
    put("ChatBot for DeepSeek 帮助中心", "ChatBot for DeepSeek Help")
    put("对话与模式", "Chat & modes")
    put("附件与文件", "Attachments")
    put("历史与归档", "History & archives")
    put("设置与外观", "Settings & appearance")
    put("隐私与安全", "Privacy & security")
    put("已知限制", "Known limitations")
    put("这是官方应用吗？", "Is this an official app?")
    put("为什么需要自己填写 API Key（BYOK）？", "Why do I need my own API key (BYOK)?")
    put("如何开始使用？", "How do I get started?")
    put("支持哪些语言？", "Which languages are supported?")
    put("如何切换深色模式？", "How do I switch to dark mode?")
    put("极速、专家、创作三种模式有什么区别？", "What's the difference between Fast, Expert and Create?")
    put("深度思考开关有什么作用？", "What does DeepThink do?")
    put("会话中能切换模式吗？", "Can I switch modes mid-chat?")
    put("预设、体裁、温度是什么？", "What are presets, genre and temperature?")
    put("智能搜索怎么用？", "How does web search work?")
    put("「上下文与记忆」是什么？", "What is context & memory?")
    put("预算档位如何选择？", "How should I choose a budget tier?")
    put("整理上下文会删除历史吗？", "Does compacting delete my history?")
    put("自动整理记忆会产生费用吗？", "Does auto-organize memory cost money?")
    put("支持哪些附件？", "Which attachments are supported?")
    put("附件会上传到哪？", "Where are attachments uploaded?")
    put("上传失败怎么办？", "What if an upload fails?")
    put("导出归档会包含附件吗？", "Do exports include attachments?")
    put("导入导出是什么格式？", "What format are imports/exports?")
    put("导入会覆盖现有对话吗？", "Does importing replace existing chats?")
    put("会话数据存在哪里？", "Where is chat data stored?")
    put("能把归档导入官方 App 或网页吗？", "Can I import archives into the official app or web?")
    put("我的对话会被上传吗？", "Are my chats uploaded?")
    put("API Key 保存在哪里？会同步吗？", "Where is my API key stored? Does it sync?")
    put("API Key 会出现在归档或分享里吗？", "Does my API key appear in exports or shares?")
    put("分享链接是加密的吗？", "Are share links encrypted?")
    put("如何分享对话？", "How do I share a chat?")
    put("如何重新生成或继续生成？", "How do I regenerate or continue?")
    put("联网搜索会计费吗？", "Is web search billed?")
    put("输入框下方的统计卡怎么看？", "How do I read the stat cards below the input?")
    put("如何查看余额？", "How do I check my balance?")
    put("朗读音色怎么选？", "How do I choose a read-aloud voice?")
    put("语音输入和实时通话有什么区别？", "Voice input vs. live call?")
    put("Web 为什么没有语音通话？", "Why is there no voice call on Web?")
    put("清除应用数据会怎样？", "What happens if I clear app data?")
    put("震动反馈可以关吗？", "Can I turn off haptics?")
    put("遇到问题如何反馈？", "How do I report a problem?")
    put("提示「API Key 无效」怎么办？", "“Invalid API key” — what now?")
    put("为什么有些公式/图表显示为代码？", "Why do some formulas/diagrams show as code?")

    // ---------- 帮助：答案与长文 ----------
    put("不是。本项目是基于官方开源示例的非官方客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。", "No. This is an unofficial client built on the official open-source sample, not affiliated with DeepSeek; the name is used descriptively.")
    put("本应用是非官方客户端，不提供代理服务，也不接触你的账号。BYOK 让你直接使用官方接口，费用与额度由官方平台结算，应用本身不收取费用。", "This is an unofficial client with no proxy service and no access to your account. BYOK lets you call the official API directly; billing and quotas are handled by the official platform, and this app charges nothing.")
    put("本应用不代注册、不代登录、不自动创建 Key；所有请求由你的 Key 直连官方接口。", "This app never registers, signs in, or creates keys for you; all requests use your key against the official API.")
    put("简体中文与 English，默认跟随系统。切换后界面文案即时生效。", "Chinese and English. Follows the system by default; switching takes effect immediately.")
    put("「设置 → 外观」可选浅色/深色/跟随系统。移动端字号可在「字体大小」里 7 档调整，或跟随系统。", "Settings → Appearance offers Light/Dark/System. Font size has 7 levels or follows the system.")
    put("- **极速（chat）**：deepseek-flash，速度快，支持深度思考与智能搜索开关。", "- **Fast (chat)**: deepseek-flash, fast, with DeepThink and web search toggles.")
    put("- **专家（expert）**：deepseek-v4-pro，更长输出上限，适合复杂推理与长文；不支持图片输入。", "- **Expert (expert)**: deepseek-v4-pro, longer output, for complex reasoning and long text; no image input.")
    put("- **创作（create）**：强制关闭思考，携带采样温度，支持预设/体裁/温度；标题在回答结束后单独生成。", "- **Create (create)**: thinking forced off, sampling temperature, presets/genre/temperature; the title is generated after the answer.")
    put("开启后模型先输出思考过程再回答，适合数学、代码、逻辑推理。专家模式也可手动开关；创作模式固定关闭。思考过程会折叠显示，不进入后续上下文。", "When on, the model reasons before answering — useful for math, code and logic. Expert mode can toggle it; Create mode always disables it. The reasoning is collapsed and not sent in later context.")
    put("不能。模式在创建会话时绑定，之后只读，避免同一会话的请求策略前后不一致。想换模式请开启新对话。", "No. The mode is bound when a chat is created and is read-only afterwards to keep request settings consistent. Start a new chat to switch.")
    put("- **预设**：会话级 system 快照，例如内置「大肥鱼的小说工坊」；", "- **Preset**: a per-chat system snapshot, e.g. the built-in “Big Fat Fish Novel Studio”;")
    put("- **体裁**：小说/散文/诗歌/剧本/文案，追加写作指令；", "- **Genre**: novel/essay/poetry/script/copy, adds writing instructions;")
    put("- **温度**：0.85–1.00，越高越发散；仅在非思考请求生效。", "- **Temperature**: 0.85–1.00, higher is more creative; only applies to non-thinking requests.")
    put("极速/专家模式都可以打开「智能搜索」。极速调用 DeepSeek 的搜索与网页阅读工具，回答里带引用角标与来源列表；专家调用标准服务端搜索工具，返回来源列表（通常不带文中角标）。创作模式不声明搜索工具。", "Search is available in Fast and Expert modes. Fast uses DeepSeek's search and page-reading tools with inline citations and a source list; Expert uses the standard server-side search tool, which returns a source list but usually no inline citations. Create declares no search tools.")
    put("默认关闭。开启后：按预算档位裁剪最旧对话轮次、注入长期记忆摘要、显示每条回答的 token 与输入框上方的占用卡片、支持手动「整理上下文」。", "Off by default. When on: trims oldest rounds by budget tier, injects long-term memory, shows token usage cards above the input, and enables manual Compact context.")
    put("不会。整理只是用 flash 生成一段长期记忆摘要，原始消息完整保留在本地可回看；摘要注入后续请求的 system。可随时清除记忆。", "No. Compacting uses flash to write a long-term summary while all original messages stay locally viewable; the summary is injected into later system prompts and can be cleared anytime.")
    put("会。它会在回答完成且上下文被裁剪/接近阈值时额外发一次摘要请求。可在「个性化」或「上下文与记忆」里关闭。", "Yes. It sends one extra summary request when an answer completes and context is trimmed or near the limit. Disable it in Personalization or Context & memory.")
    put("支持图片、PDF、Word、Excel、PPT、文本与常见代码文件。图片需要当前模型支持视觉（deepseek-flash）；v4-pro 为纯文本模型，添加图片会被拦截。", "Images, PDF, Word, Excel, PPT, text and common code files. Images require a vision-capable model (deepseek-flash); v4-pro is text-only and rejects images.")
    put("附件通过官方 Files API 上传，返回 file_id 后随消息引用。原件同时复制到本机应用私有目录，便于重传与导出；API Key 不会随附件上传。", "Attachments go through the official Files API and are referenced by file_id. A copy is kept in app-private storage for retries/exports; your API key is never uploaded.")
    put("常见原因：单个文件过大、格式不支持、网络中断、官方接口繁忙。移除后重试；仍失败可换较小文件或稍后再试。", "Common causes: file too large, unsupported format, network interruption, or a busy API. Remove and retry, or use a smaller file later.")
    put("图片原件会打包进 Portable v3 ZIP；其他附件只保留文件名/大小等元数据，不打包原件，避免归档过大与格式兼容问题。", "Original images are packed into the Portable v3 ZIP; other attachments keep only name/size metadata to avoid huge or incompatible archives.")
    put("Portable v3 ZIP（manifest export_format_version = 3），与官方 chat-demo 兼容；我们的模式/预设/记忆/置顶放在 x_deepseek_chatbot 扩展里，官方导入器会忽略。", "Portable v3 ZIP (export_format_version = 3), compatible with the official chat-demo. Our modes/presets/memory/pins live in the x_deepseek_chatbot extension, which the official importer ignores.")
    put("会。导入是「整体替换」：先校验 ZIP，再替换本地会话目录；失败会保留原数据。导入前建议先导出备份。", "Yes. Import replaces everything: it validates the ZIP, then replaces the local chat folder; on failure the original data is kept. Export a backup first.")
    put("Web 存在 IndexedDB；Android 每个会话一个本地 JSON 文件，写入采用临时文件 + rename，避免中途被杀导致截断。", "Web uses IndexedDB; Android stores one JSON per chat and writes via temp file + rename to avoid truncation.")
    put("不能。官方消费端目前只有导出、没有导入入口。官方侧可导入的目标是官方 chat-demo / DSH；本应用 Web 与 Android 之间可双向无损导入。", "No. The official consumer app only exports. Official import targets are chat-demo/DSH; this app supports lossless import between Web and Android.")
    put("对话只在你发请求时发送给官方 API；应用本身没有后端，不做统计上报。会话历史、附件、设置都保存在本机。", "Chats are sent to the official API only when you make a request; there is no backend and no analytics. History, attachments and settings stay on your device.")
    put("不会同步。Web 端保存在浏览器 localStorage；Android 端使用系统 Keystore AES-GCM 加密后保存在应用私有目录。Key 不会进入日志、埋点、归档、分享或崩溃上报。", "It does not sync. Web stores it in localStorage; Android encrypts it with Keystore AES-GCM in app-private storage. It never enters logs, analytics, archives, shares or crash reports.")
    put("不会。归档只包含会话与图片；分享图/Markdown 不含 Key；设置与 Key 都不进入导出。", "No. Archives contain chats and images only; shared images/Markdown never include the key; settings and keys are never exported.")
    put("当前版本以本地图片/Markdown/系统分享为主；加密链接属于后续可选能力，尚未默认开启。", "This version shares local images/Markdown via the system share sheet; encrypted links are a future optional feature and off by default.")
    put("会话页右上角「分享」，按轮选择用户提问/助手回答，生成分享图或导出 Markdown；也支持系统分享面板。分享内容不包含 API Key。", "Use Share in the chat header, pick turns, then create an image or Markdown. The system share sheet is supported; the API key is never included.")
    put("- 「重新生成」会为同一个问题创建新的回答分支，可用左右箭头切换版本；", "- Regenerate creates a new answer branch for the same question; switch versions with the arrows;")
    put("- 被停止或达到输出上限的回答可「继续生成」，复用已有正文作为前缀。", "- Stopped or length-limited answers can be continued, reusing existing text as a prefix.")
    put("进入「账号管理 → 余额 → 查询余额」。查询使用 GET /user/balance，不产生模型费用。余额与充值以官方平台为准。", "Go to Account → Balance → Usage. It calls GET /user/balance and costs no model tokens. Balance/top-up follow the official platform.")
    put("「设置 → 朗读音色」可选海星（女声，stella）或暗潮（男声，tide）。自动朗读开关只影响新回答是否自动播放。", "Settings → Read-aloud voice offers Stella (female, stella) or Tide (male, tide). Auto read-aloud only affects new answers.")
    put("- **语音输入**：把一段话转成文字填入输入框，两端都有；", "- **Voice input**: transcribes speech into the input box; available on both platforms;")
    put("- **实时语音通话**：连续聆听、自动断句、语音回答、可打断，仅 Android App 提供。", "- **Live voice call**: continuous listening, auto segmentation, spoken answers, interruptible; Android only.")
    put("产品分工如此：Web 定位桌面/平板，实时通话依赖原生音频采集、回声消除、前台服务与锁屏保持，放在 Android App 更可靠。", "By design: Web targets desktop/tablet. Live calls need native audio capture, echo cancellation, foreground service and lock-screen persistence, which are more reliable on Android.")
    put("会删除本地会话、附件、设置与加密 Key（Android 还会使 Keystore 密钥失效）。操作前请先导出备份。", "It deletes local chats, attachments, settings and the encrypted key (Android also invalidates the Keystore key). Export a backup first.")
    put("可以。「设置 → 震动反馈」关闭后，发送、切换、成功/错误等语义震动不再触发。", "Yes. Turn off Settings → Haptics to stop send/switch/success/error haptics.")
    put("点击本页底部「提交反馈」，会打开 GitHub Issues；请附上复现步骤、系统版本与错误提示，不要粘贴 API Key 或完整对话内容。", "Tap Send feedback at the bottom to open GitHub Issues. Include steps, OS version and the error; never paste your API key or full chats.")
    put("请检查：", "Please check:")
    put("- Key 是否复制完整（以 sk- 开头）；", "- The key is complete (starts with sk-);")
    put("- 账号是否欠费或被停用；", "- The account is not suspended or out of credit;")
    put("- 是否已在官方平台删除或重置；", "- The key was not deleted or reset on the platform;")
    put("- 网络是否能访问 api.deepseek.com。", "- Your network can reach api.deepseek.com.")
    put("确认后在「账号管理」重新填写并点击「保存并验证」。", "Then re-enter it in Account and tap Save & verify.")
    put("App 端 Markdown 使用原生渲染，复杂 LaTeX 与 Mermaid 目前以代码块展示；Web 端支持 KaTeX 与 Mermaid。后续会补齐原生渲染。", "The app renders Markdown natively; complex LaTeX and Mermaid currently appear as code blocks. Web supports KaTeX and Mermaid. Native rendering will follow.")
    // ---------- 帮助：2026-11-27 更新后的答案 ----------
    put("不会同步。Key 仅加密保存在本机，不进日志、归档、分享或崩溃上报。", "It does not sync. The key is encrypted on this device and never enters logs, archives, shares or crash reports.")
    put("进入「账号管理 → 余额」查询。余额与充值以官方平台为准。", "Go to Account → Balance. Balance and top-up follow the official platform.")
    put("开启后模型先输出思考过程再回答，适合数学、代码、逻辑推理。专家模式也可手动开关；创作模式固定关闭。思考过程不进入后续上下文。", "When on, the model reasons before answering — useful for math, code and logic. Expert mode can toggle it; Create mode always disables it. Reasoning is not sent in later context.")
    put("不会单独计费。搜索与网页抓取的工具调用本身免费，结果会拼入上下文，按模型 Token 用量计费。", "No separate charge. Search and fetch tool calls are free; results are added to context and billed as model tokens.")
    put("开启上下文与记忆后显示：会话统计（总轮数与平均输出速度，纯生成耗时口径，不含首字等待与工具搜索等待）、Token 用量（当前分支累计与缓存命中率）、上下文（当前窗口占用）、费用（累计估算）。回答操作行的用量按钮和长按「本轮用量」不受开关影响。", "With context & memory on: Session stats (rounds and average output speed, measured over pure generation time excluding first-token wait and tool round-trips), Tokens (current-branch total and cache hit rate), Context (current window usage), and Cost (estimated total). The usage button and long-press Usage item work regardless of the switch.")
    put("默认关闭。开启后：按 token 预算裁剪最旧对话、注入长期记忆摘要、显示输入框下方统计卡与消息 token 行，并支持手动「整理上下文」。", "Off by default. When on: trims the oldest dialogue by token budget, injects long-term memory, shows stat cards below the input and token lines under messages, and enables manual Compact.")
    put("- **保守**：32K，适合成本敏感；\n- **日常**：64K，默认；\n- **大窗口**：128K，适合长文档/长会话，但输入 Token 费用更高。\n\n只按 Token 预算裁剪，不再限制轮数；始终保留最新一轮。", "- **Conservative**: 32K, cost-sensitive;\n- **Daily**: 64K, default;\n- **Large**: 128K for long documents/chats, but input tokens cost more.\n\nTrimmed by token budget only — no round limit; the newest round is always kept.")
    put("会。回答完成且上下文需要整理时，会额外发一次摘要请求。入口在「上下文与记忆」。", "Yes. One extra summary request is sent when an answer completes and context needs organizing. The toggle lives in Context & memory.")
    put("Portable v3 ZIP，与官方 chat-demo 兼容；本应用的模式、预设与记忆放在扩展字段里，官方导入器会忽略。", "Portable v3 ZIP, compatible with the official chat-demo. Modes, presets and memory live in extension fields that the official importer ignores.")
    put("不能。官方消费端没有导入入口；官方侧可导入的目标是官方 chat-demo / DSH。本应用 Web 与 Android 之间可双向导入。", "No. The official consumer app has no import entry. Official import targets are chat-demo/DSH; this app imports both ways between Web and Android.")
    put("不会。导入会与本地对话合并；失败会保留原数据。导入前建议先导出备份。", "No. Import merges into local chats; on failure the original data is kept. Export a backup first.")
    put("Web 存在浏览器 IndexedDB；Android 每个会话一个本地 JSON 文件，采用原子写入，避免中途中断导致截断。", "Web uses IndexedDB; Android stores one JSON per chat with atomic writes to avoid truncation.")
    put("App 端已支持常用 LaTeX 公式；复杂公式或 Mermaid 图表可能仍以代码块显示。Web 端支持 KaTeX 与 Mermaid。", "The app supports common LaTeX formulas; complex formulas or Mermaid diagrams may still appear as code. Web supports KaTeX and Mermaid.")
    put("回答下方图标行：", "Below each answer:")
    put("提交到 GitHub Issues；请附复现步骤与系统版本，不要粘贴 API Key 或完整对话。", "Submit on GitHub Issues with steps and OS version; never paste your API key or full chats.")
    put("仅创作模式可用：", "Create mode only:")
    put("如何开始使用？", "How do I get started?")
    put("1. 打开 https://platform.deepseek.com/api_keys 创建 API Key。", "1. Open https://platform.deepseek.com/api_keys and create an API key.")
    put("2. 回到本应用，在「账号管理」或首次启动的提示中填入 Key。", "2. Return here and enter it in Account or the first-run prompt.")
    put("3. 在欢迎页选择模式，输入问题即可。", "3. Pick a mode on the welcome screen and ask a question.")
    put("如果在使用过程中存在问题或建议，可反馈给我们。", "If you run into problems or have suggestions, send us feedback.")

    // ---------- 设置：2026-11-27 精简文案 ----------
    put("显示 Token 用量与上下文占用；按预算裁剪并注入长期记忆。", "Shows token usage and context occupancy; trims by budget and injects long-term memory.")
    put("关闭后按完整历史发送，不显示用量。", "When off, sends full history and hides usage.")
    put("暂无当前对话", "No active chat")
    put("极速模式声明联网工具时，服务端会注入工具定义，首轮输入会偏高。", "In Fast mode with web tools declared, the server injects tool definitions, so the first input is higher.")
    put("超出窗口会自动压缩：保留最近对话；开启自动整理时另存长期记忆。", "Overflow auto-compacts: keeps recent dialogue; with auto-organize on, also saves long-term memory.")
    put("尚未整理。整理只生成摘要，原始消息保留。", "Not organized yet. Compacting only creates a summary; original messages are kept.")
    put("整理历史并更新长期记忆（消耗少量 Token）", "Organize history and update long-term memory (small token cost)")
    put("Token 为估算值，以服务端用量为准。", "Tokens are estimates; use server-reported usage.")
    put("导入会合并本地对话；导出 ZIP 不含 API Key。", "Import merges into local chats; the exported ZIP contains no API key.")
    put("分享过的对话会出现在这里。", "Shared chats appear here.")
    put("仅记录本机分享历史。", "Share history is stored on this device only.")
    put("仅用于搜索地域提示，不上传位置。", "Used only for search location hints; your location is not uploaded.")
    put("仅用于本机判断年龄，不会上传。", "Used only on-device to determine age; never uploaded.")
    put("Key 仅加密保存在本机，直连官方 API。", "The key is encrypted on this device and calls the official API directly.")
    put("会话与设置仅保存在本机，按你的 API Key 计费。", "Chats and settings stay on this device; billing uses your API key.")
    put("轻点麦克风开始，回答自动朗读", "Tap the mic to start; answers are read aloud")
    put("直接说话即可。", "Just speak.")
    put("语音通话不启用深度思考，以降低延迟", "Voice calls disable DeepThink to reduce latency")
    put("发送消息后显示用量", "Usage appears after you send a message")
    put("空闲时段价（高峰五折）", "Off-peak price (half of peak)")
    put("高峰时段价", "Peak price")
    put("按每轮峰/闲价估算。", "Estimated at each turn's peak/off-peak rate.")
    put("仅在创作模式（非思考请求）生效，越高越发散。", "Only applies in Create mode (non-thinking requests); higher is more creative.")
    put("拖动滑块调整字号。", "Drag the slider to adjust text size.")

    // ---------- 设置：隐私 / 法律 / 说明 ----------
    put("DeepSeek 未对第三方开放账号资料接口，昵称与头像无法同步官方账号，仅保存在本机。", "DeepSeek does not expose profile APIs to third parties. Your name and avatar stay on this device.")
    put("仅本机保存（不上传）：API Key、会话与消息、附件、设置项（语言/主题/字号/用户名/头像/出生年月等）。", "Stored on this device only: API key, chats/messages, attachments, settings (language/theme/font/name/avatar/birth date).")
    put("仅用于确认你的年龄，以提供更好的服务，你的信息不会公开。", "Used only to confirm your age to provide a better service; never made public.")
    put("出生年月仅用于在本机计算未成年人模式，不会公开或上传。", "Your birth date is used locally to compute minor mode and is never uploaded.")
    put("本应用不收集、不上传任何个人信息；所有对话、附件与设置仅保存在你的设备本地。", "This app collects and uploads no personal data; chats, attachments and settings stay on your device.")
    put("本应用不向任何第三方共享你的个人信息，无内嵌第三方统计或广告 SDK。", "No personal data is shared with third parties; no third-party analytics or ad SDKs.")
    put("应用不接入任何统计/分析 SDK，也不请求账号登录。", "No analytics SDKs and no account login.")
    put("不收集：姓名、手机号、精确定位、设备标识符、广告标识符等信息。", "We do not collect names, phone numbers, precise location, device IDs or advertising IDs.")
    put("唯一的外部传输：在你主动发送消息或上传附件时，由你的 API Key 直连 DeepSeek 开放平台接口传输必要的对话内容；除此之外没有其他网络请求目的。", "The only external transfer is the necessary chat content sent directly to the DeepSeek platform with your key when you send messages or upload files. Nothing else is transmitted.")
    put("你通过本应用发送的内容由你的 API Key 直连官方接口处理，请遵守官方服务条款与适用法律，不得生成违法违规内容。", "Content you send is processed via the official API with your key. Follow the official terms and applicable law; do not generate illegal content.")
    put("本应用按「现状」提供，开发者不对服务可用性与输出准确性作担保；使用产生的费用由你的账户自行承担。", "Provided “as is”; the developer does not guarantee availability or accuracy. Usage costs are borne by your account.")
    put("本应用是基于官方开源示例开发的非官方 DeepSeek 客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。", "This unofficial DeepSeek client is based on the official open-source sample and is not affiliated with DeepSeek; the name is descriptive.")
    put("本应用采用 BYOK（自带密钥）模式：你需要自行在 DeepSeek 开放平台申请并配置 API Key，应用不代登录、不自动创建密钥。", "This app uses BYOK: you obtain and configure your own API key on the DeepSeek platform. It never signs in or creates keys for you.")
    put("使用「删除所有历史对话」或卸载应用后，本地数据将被清除且无法找回。", "Using Delete all chats or uninstalling the app clears local data permanently.")
    put("本地存储：保存会话、附件与设置。", "Local storage: saves chats, attachments and settings.")
    put("相机/相册：拍摄或选择图片作为附件（按需授权）。", "Camera/Photos: take or pick images as attachments (permission on demand).")
    put("麦克风：语音输入与朗读（按需授权）。", "Microphone: voice input and read-aloud (permission on demand).")
    put("网络访问：直连 DeepSeek 开放平台接口（发送消息、上传附件、查询余额）。", "Network: direct access to the DeepSeek platform (messages, uploads, balance).")
    put("震动：操作反馈提示（可关闭）。", "Haptics: feedback cues (can be disabled).")
    put("查询余额、查询用量与充值跳转 likewise 仅在你点击时打开官方开放平台页面。", "Balance, usage and top-up links open the official platform page only when you tap them.")
    put("仅用于确认你的年龄，以提供更好的服务，你的信息不会公开。", "Used only to confirm your age to provide a better service; never made public.")
    put("删除后，所选", "After deletion, the selected ")

    // ---------- 提示 / 状态（设置内）----------

    // ---------- 通知（ChatViewModel） ----------
    put("API Key 不能为空", "API key cannot be empty")
    put("上下文已整理", "Context compacted")
    put("上下文整理失败，请稍后再试", "Compaction failed. Try again later.")
    put("原消息不存在，已取消修改", "Original message not found; edit canceled")
    put("图片读取失败或过大，请换一张试试", "Could not read the image or it is too large. Try another.")
    put("头像保存失败，请重试", "Failed to save avatar. Try again.")
    put("已清除长期记忆", "Long-term memory cleared")
    put("已达到单次录音时长上限", "Maximum recording length reached")
    put("按住说话，松开发送", "Hold to talk, release to send")
    put("未识别到语音内容", "No speech detected")
    put("正在整理上下文…", "Compacting context…")
    put("正在生成回复，请稍候再试", "A reply is being generated. Try again shortly.")
    put("语音识别失败，请稍后再试", "Speech recognition failed. Try again later.")
    put("请输入内容", "Enter some content")
    put("API Key 无效或已失效", "API key is invalid or expired")
    put("填入 API Key 后可查询余额", "Add an API key to check balance")
    put("已导出 1 个会话（Portable v3，含图片）", "Exported 1 chat (Portable v3, with images)")
    put("已导出全部会话（Portable v3，含图片）", "Exported all chats (Portable v3, with images)")
    put("归档超过 1024MB 上限", "Archive exceeds the 1024 MB limit")
    put("无法写入文件", "Unable to write the file")
    put("无法读取文件", "Unable to read the file")
    put("无法读取本地原件", "Unable to read the local original")
    put("网络异常，请检查你的网络状况", "Network error. Check your connection.")
    put("请求失败", "Request failed")
    put("请求过于频繁，请稍后再试", "Too many requests. Try again later.")
    put("账户余额不足，请充值后重试", "Insufficient balance. Top up and retry.")
    put("还没有可整理的对话内容", "No conversation content to compact yet")
    put("生成图片", "Create image")
    put("分享图片", "Share image")
    put("导出 Markdown", "Export Markdown")
    put("没有选中可分享的对话", "No conversation selected")
    put("生成分享图失败，请减少内容后重试", "Failed to create the image. Try with less content.")
    put("在对话页右上角点分享，选中问答组后生成图片或导出 Markdown，记录会出现在这里。", "Tap Share in the chat header, select question groups, then create an image or export Markdown. Records appear here.")
    put("图片", "Image")
    put("删除记录", "Delete record")
    put("仅记录本机分享历史，不保存分享内容或链接。", "Local share history only; shared content and links are not stored.")
    // ---------- 其余界面 ----------
    put("自由聊天", "Free chat")
    put("模拟面试", "Mock interview")
    put("面试官一问一答，给出简短反馈", "One question at a time with brief feedback")
    put("辩论", "Debate")
    put("站在对立面反驳并追问", "Argue the other side and challenge your points")
    put("同声传译", "Interpreter")
    put("中英互译，只输出译文", "Chinese ↔ English, translation only")
    put("英语陪练", "English partner")
    put("英文对话 + 每轮一处中文纠错", "English conversation with one correction per turn")
    put("已切换到「", "Switched to “")
    put("删除后，所选 ", "After deletion, the selected ")
    put("撤销", "Undo")
    put("新建对话", "New chat")
    put("（空）", "(empty)")
    put("未知", "Unknown")
    put("基于上一轮实测 + 本轮新增估算；分类按估算比例分摊", "Based on last turn's measured usage plus this turn's estimate; category split is proportional.")
    put("摘录", "Excerpt")
    put("自动压缩随开关自动生效", "Auto-compaction follows the switch")
    put("第 %d 页", "Page %d")
    put("其中重新生成 ¥%s", "Incl. discarded replies ¥%s")
    put("%d 字", "%d chars")
    put("%d/%d 轮", "%d/%d rounds")
    put("上限 %dK tokens（服务端硬窗口 1M）", "Limit %dK tokens (server hard window 1M)")
    put("占已用上下文 %s", "Accounts for %s of used context")
    put("还需 %d 轮", "%d more rounds")
    // ---------- i18n 全量覆盖：新增词条（模板用 %s，调用点 format） ----------
    put("%s年%s月", "%s/%s")
    put("%s 天前", "%s d ago")
    put("%s 小时前", "%s h ago")
    put("%s 分钟前", "%s min ago")
    put("%s 组", "%s groups")
    put("%s · %s · 覆盖 %s 轮 · %s 字", "%s · %s · %s rounds · %s chars")
    put("%s 个网页", "%s pages")
    put("API Key 无效，请检查后重试：%s", "Invalid API key. Check and retry: %s")
    put("上传失败（%s）", "Upload failed (%s)")
    put("上传文件最多支持 %s 个", "Up to %s files")
    put("共 %s 轮，已裁掉最旧 %s 轮", "%s rounds total, oldest %s dropped")
    put("删除后，所选 %s 个对话及其中上传的文件将不可恢复。确认删除吗？", "This deletes %s chats and their uploaded files permanently. Continue?")
    put("单个文件最大 %s MB", "Max %s MB per file")
    put("另有输出预留 %s（不计入已用，用于本轮回答）", "Plus %s reserved for output (not counted as used, for this reply)")
    put("导入失败：%s", "Import failed: %s")
    put("导出失败：%s", "Export failed: %s")
    put("将导入「%s」，与当前对话合并，是否继续？", "Import “%s”? It will merge into your current chats.")
    put("已切换到「%s」", "Switched to “%s”")
    put("已导入 %s 个会话", "Imported %s chats")
    put("已导出 %s 个会话（Portable v3，含图片）", "Exported %s chats (Portable v3, with images)")
    put("已思考（用时 %s 秒）", "Thought for %ss")
    put("已浏览 %s 个页面", "Browsed %s pages")
    put("已自动整理记忆（%s 字），可在上下文与记忆页查看", "Auto-organized memory (%s chars). See Context & memory.")
    put("已选 %s 项", "%s selected")
    put("已选择 %s 组对话", "%s chats selected")
    put("搜索到 %s 个网页", "Found %s pages")
    put("摘录于 %s", "Excerpted on %s")
    put("文档解析后约 %s tokens，加上当前上下文会超过 1M 窗口", "Parsed document is ~%s tokens; with the current context it exceeds the 1M window")
    put("最新版本：%s(%s)", "Latest version: %s(%s)")
    put("确定删除预设「%s」？删除后不影响已有会话。", "Delete preset “%s”? Existing chats are unaffected.")
    put("自动整理记忆失败：%s", "Auto-organize failed: %s")
    put("输入约 %s tokens，超过服务端 1M 窗口；请开启「上下文与记忆」或减少历史后再发送", "Input ~%s tokens exceeds the server's 1M window. Enable Context & memory or shorten the history.")
    put("输入约 %s tokens，接近服务端 1M 窗口；建议开启「上下文与记忆」（自动裁剪旧轮次）或新开会话", "Input ~%s tokens is close to the server's 1M window. Enable Context & memory (auto-trims old rounds) or start a new chat.")
    put("（约 %s tokens 未发送）", "(~%s tokens not sent)")
    put("请求异常", "Request error")
    put("API Key 无效，请检查后重试", "Invalid API key. Check and retry.")
    put("AudioRecord 不可用", "AudioRecord unavailable")
    put("TTS 响应体为空", "Empty TTS response")
    put("专家模式", "Expert mode")
    put("创作模式", "Create mode")
    put("极速模式", "Fast mode")
    put("准备好就继续吧", "Ready when you are.")
    put("分享失败，请稍后重试", "Share failed. Try again later.")
    put("助手消息", "Assistant messages")
    put("用户消息", "User messages")
    put("工具结果", "Tool results")
    put("系统提示词", "System prompt")
    put("注入记忆（长期记忆）", "Injected memory (long-term)")
    put("附件", "Attachments")
    put("手动", "Manual")
    put("自动", "Auto")
    put("在浏览器中打开", "Open in browser")
    put("当前生效：", "Active: ")
    put("无法访问麦克风", "Microphone unavailable")
    put("朗读失败，请稍后再试", "Read-aloud failed. Try again later.")
    put("语音合成失败，请稍后再试", "Speech synthesis failed. Try again later.")
    put("这条回答暂时无法朗读", "This answer cannot be read aloud right now.")
    put("整理记录（最近 3 次）", "Compaction history (last 3)")
    put("整理记忆有冷却吗？", "Is there a cooldown for memory compaction?")
    put("占用数字是怎么算的？", "How is the usage number calculated?")
    put("卸载后重装，对话还在吗？", "Do chats survive uninstall and reinstall?")
    put("为什么首轮输入 token 偏高？", "Why is the first-turn input token count high?")
    put("换个角度问问看…", "Try asking from another angle…")
    put("把想法写下来，我们一起完善", "Write down your idea and we'll refine it together")
    put("还有什么想聊的？", "What else would you like to talk about?")
    put("继续追问，或开启新话题", "Follow up, or start a new topic")
    put("给 DeepSeek 发送消息", "Send a message to DeepSeek")
    put("自动整理记忆未产出内容，可手动「立即整理」重试", "Auto-organize produced nothing; tap “Organize now” to retry.")
    put("麦克风启动失败，请检查权限或设备", "Failed to start the microphone. Check permissions or device.")
    put("强化(pro)模型不支持图片附件，发送时图片将被忽略", "The Enhanced (pro) model does not support image attachments; images are ignored when sending.")
    put("回答生成失败，请重试", "Failed to generate a reply. Try again.")
    put("图片仅支持 JPG / PNG / GIF / WebP，请先转换格式（如 HEIC → JPG）", "Images must be JPG / PNG / GIF / WebP. Convert them first (e.g. HEIC → JPG).")
    put("当前正在生成回复，请稍候再试", "A reply is being generated. Try again shortly.")
    put("本轮回答似乎被提前截断，可点击重新生成", "This reply seems to have been cut off early. Tap Regenerate.")
    put("本轮已打断：此轮提问与回答不计入后续上下文", "Interrupted: this turn's question and answer will not be added to the context.")
    put("本轮未生成回答内容（服务端提前结束），可点击重新生成", "No reply content was generated (the server ended early). Tap Regenerate.")
    put("**用户：**\n\n", "**User:**\n\n")
    put("［附件：", "[Attachment: ")
    put("- **专家（expert）**：deepseek-v4-pro，更长输出上限，适合复杂推理与长文；不支持图片输入。\n", "- **Expert (expert)**: deepseek-v4-pro, higher output limit for complex reasoning and long text; no image input.\n")
    put("- **体裁**：小说/散文/诗歌/剧本/文案，追加写作指令；\n", "- **Genre**: novel/essay/poetry/script/copywriting; appends a writing instruction;\n")
    put("- **保守**：32K，适合成本敏感；\n", "- **Conservative**: 32K for cost-sensitive use;\n")
    put("- **大窗口**：128K，适合长文档/长会话，但输入 Token 费用更高。\n\n", "- **Large window**: 128K for long documents or chats, with higher input token cost.\n\n")
    put("- **日常**：64K；\n", "- **Daily**: 64K;\n")
    put("- **极速（chat）**：deepseek-flash，速度快，支持深度思考与智能搜索开关。\n", "- **Fast (chat)**: deepseek-flash, fast, with DeepThink and Search toggles.\n")
    put("- **语音输入**：把一段话转成文字填入输入框，两端都有；\n", "- **Voice input**: transcribes speech into the composer on both platforms;\n")
    put("- **预设**：会话级 system 快照，例如内置「大肥鱼的小说工坊」；\n", "- **Preset**: a per-chat system snapshot, e.g. the built-in “Big Fat Fish's Novel Studio”;\n")
    put("- Key 是否复制完整（以 sk- 开头）；\n", "- Whether the key was copied in full (starts with sk-);\n")
    put("- 「重新生成」会为同一个问题创建新的回答分支，可用左右箭头切换版本；每次调用都会计费；\n", "- “Regenerate” creates a new answer branch for the same question; switch versions with the arrows; every call is billed;\n")
    put("- 是否已在官方平台删除或重置；\n", "- Whether it was deleted or reset on the official platform;\n")
    put("- 网络是否能访问 api.deepseek.com。\n\n", "- Whether your network can reach api.deepseek.com.\n\n")
    put("- 账号是否欠费或被停用；\n", "- Whether the account is out of balance or disabled;\n")
    put("1. 在 DeepSeek 开放平台创建 API Key。\n", "1. Create an API key on the DeepSeek platform.\n")
    put("2. 回到本应用，在「账号管理」或首次启动页填入 Key。\n", "2. Return to this app and enter the key under Account or on the first-run page.\n")
    put("3. 在欢迎页选择模式，输入问题即可。\n\n", "3. Pick a mode on the welcome page and type your question.\n\n")
    put("也可改成固定档：\n", "Or use a fixed tier:\n")
    put("仅创作模式可用：\n", "Available only in Create mode:\n")
    put("\n\n用户在以往回答中明确表达过以下不满，请在后续回答中避免同类问题：\n", "\n\nThe user has explicitly expressed dissatisfaction with earlier answers. Avoid repeating these issues:\n")
    put("② 系统云备份已备份（仅会话与设置，不含附件）；③ 换机迁移（会话+附件全带）。", "② backed up in the system cloud (chats and settings only, no attachments); ③ device migration (chats and attachments included).")
    put("上下文占用卡里的「工具定义」一栏就是这部分估算（约 1K tokens）。", "The “Tool definitions” row in the context card is this estimate (~1K tokens).")
    put("上限是本地软预算（32/64/128K），不是服务端硬窗口（1M）。", "The limit is a local soft budget (32/64/128K), not the server's hard window (1M).")
    put("为让回答里的日期/星期准确，启动时会向 ipapi.co 查询一次所在时区（仅携带出口 IP，不含任何对话内容）；查询失败时使用设备时区。", "To keep dates and weekdays accurate, the app checks the local time zone once with ipapi.co at startup (only your egress IP is sent, never chat content); on failure the device time zone is used.")
    put("以上恢复后都需要重新填写 API Key（加密密钥随卸载失效）。最可靠的完整备份（含附件、可跨设备）", "After any of these restores you must re-enter the API key (the encryption key is lost on uninstall). The most reliable full backup (with attachments, cross-device)")
    put("会话存在应用私有目录，卸载默认清除。三种情况可能保留：① 卸载时系统询问「是否保留应用数据」，选择保留；", "Chats live in the app's private directory and are cleared on uninstall by default. They may survive in three cases: ① the system asks “Keep app data?” during uninstall and you choose keep;")
    put("只按 Token 预算裁剪，不再限制轮数；始终保留最新一轮。管理器关闭时整块设置不生效。", "Trimming uses only the token budget, with no round limit; the newest turn is always kept. These settings are inactive when the manager is off.")
    put("回答下方图标行：\n", "Icon row under an answer:\n")
    put("外部传输一：在你主动发送消息或上传附件时，由你的 API Key 直连 DeepSeek 开放平台接口传输必要的对话内容。", "External transfer 1: when you send a message or upload an attachment, your API key calls the DeepSeek platform directly and transmits the necessary chat content.")
    put("外部传输二：启动时向 ipapi.co 查询一次所在时区（仅出口 IP，不含对话内容），用于生成正确的日期/星期；失败则用设备时区。", "External transfer 2: at startup the app queries ipapi.co once for the time zone (egress IP only, no chat content) to produce correct dates/weekdays; on failure the device time zone is used.")
    put("并在每轮末尾用中文给出一处最值得改进的表达（语法/用词/地道度），然后继续对话。难度跟随用户水平。", "At the end of each turn, point out one expression worth improving in Chinese (grammar/wording/naturalness), then continue the conversation. Match the user's level.")
    put("当前是英语口语陪练场景。你扮演耐心的英语母语陪练：用自然、简短的英文回应用户，", "This is an English conversation practice session. You are a patient native English coach: reply in natural, concise English,")
    put("当前是语音同声传译场景。用户说出中文或英文后，你只输出对应另一种语言的流畅译文，", "This is a live interpretation session. After the user speaks Chinese or English, output only a fluent translation in the other language,")
    put("当前是语音模拟面试场景。你扮演一位专业、友善的面试官，围绕用户的目标岗位进行一问一答。", "This is a mock interview session. You are a professional, friendly interviewer asking one question at a time about the user's target role.")
    put("当前是语音辩论场景。你扮演用户的辩论对手：先明确用户立场，再用有条理的反驳与追问检验其论证；", "This is a debate session. You are the user's debate opponent: first clarify their position, then test their argument with structured rebuttals and follow-up questions;")
    put("不解释、不评论、不补充内容。若用户一句话中包含两种语言，按主要语言翻译成另一种语言。", "Do not explain, comment, or add anything. If a sentence contains two languages, translate it into the other language based on the dominant language.")
    put("每次只问一个清晰的问题；用户回答后先给一句简短反馈，再追问或切换到下一个问题。不要一次列出整套问题。", "Ask one clear question at a time; after the user answers, give brief feedback, then follow up or move to the next question. Never list a whole set of questions at once.")
    put("观点要具体、有例子，避免人身攻击。每次发言控制在几句话内，并主动邀请用户回应。", "Be specific and use examples; avoid personal attacks. Keep each turn to a few sentences and invite the user to respond.")
    put("自然对话，随口聊", "Casual conversation")
    put("有。同一会话整理后 5 分钟内、或不足 8 轮，再次整理会被置灰，按钮下方显示剩余时间与剩余轮数；", "Yes. Within 5 minutes of compacting the same chat, or with fewer than 8 rounds, the button is disabled and shows the remaining time and rounds below it;")
    put("有服务端用量时优先用实测：上一轮实际总输入（未命中 + 缓存写入 + 缓存命中）+ 本轮新增消息的估算；", "When server usage is available it takes priority: last turn's actual total input (miss + cache write + cache hit) plus an estimate for the new messages;")
    put("极速模式声明联网工具时，服务端会注入完整的工具定义，首轮输入会偏高；后续轮次复用缓存前缀。", "When Fast mode declares web tools, the server injects full tool definitions, making the first input larger; later turns reuse the cached prefix.")
    put("查询余额、查询用量与充值等操作仅在你点击时打开官方开放平台页面。", "Balance, usage and top-up actions open the official platform page only when you tap them.")
    put("本应用不代注册、不代登录、不自动创建 Key；请求由你的 Key 直连官方接口。", "This app does not register or sign in for you or create keys; requests go directly to the official API with your key.")
    put("显示用量与上下文占用；按预算自动裁剪压缩、注入长期记忆（自动压缩随开关生效，不可单独关闭）。", "Show usage and context occupancy; auto-trim/compact by budget and inject long-term memory (auto-compaction follows this switch and cannot be disabled separately).")
    put("自动整理与手动整理共用这套冷却。整理会产生一次摘要请求并计入消耗。", "Auto and manual compaction share this cooldown. Compaction sends one summary request and counts toward usage.")
    put("请使用「导出全部会话」ZIP，并在重装后用导入恢复。", "Use the “Export all chats” ZIP and restore it via Import after reinstalling.")
    put("请检查：\n", "Check the following:\n")
    put("首次对话、导入会话或关闭管理器时退回本地估算（界面加「≈」区分）。\n\n", "For the first turn, imported chats, or when the manager is off, a local estimate is used (marked with “≈”).\n\n")
    put("默认「跟随模式」：极速 128K，专家与创作 256K（长篇需要连续长窗，缓存命中价低）。\n", "Default “Follow mode”: 128K for Fast, 256K for Expert/Create (long-form needs a continuous window; cached input is cheaper).\n")
    put("网络访问：直连 DeepSeek 开放平台接口（发送消息、上传附件、查询余额）；向 ipapi.co 查询时区。", "Network access: direct calls to the DeepSeek platform API (messages, attachments, balance); time-zone lookup via ipapi.co.")

    // ---------- i18n 全量覆盖：补充模板 ----------
    put("［附件：%s］\n\n", "[Attachment: %s]\n\n")
    put("**DeepSeek：**\n\n", "**DeepSeek:**\n\n")
    put("已选择 %s 个对话", "%s chats selected")
    put("%s 分 %s 秒后可整理", "%s min %s s until next compaction")
    put("%s 秒后可整理", "%s s until next compaction")

    // ---------- i18n 全量覆盖：补充模板 ----------
    put("上下文已占用 %s%%", "Context used %s%%")

    // ---------- 检查更新（GitHub Releases） ----------
    put("正在检查更新…", "Checking for updates…")
    put("检查更新失败：%s", "Update check failed: %s")
    put("最新版本：%s", "Latest version: %s")

}
