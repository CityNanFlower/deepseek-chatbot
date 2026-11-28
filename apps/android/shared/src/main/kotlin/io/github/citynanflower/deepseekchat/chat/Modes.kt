package io.github.citynanflower.deepseekchat.chat

import io.github.citynanflower.deepseekchat.api.ChatModel
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.local.LocalSession

/**
 * 会话级模式（与 Web `modes/modes.ts` 一致）：
 * - chat（极速）：flash，思考/搜索跟随开关，服务端联网工具；
 * - expert（专家）：v4-pro，思考可开关，联网搜索走 Anthropic 标准 web_search 服务端工具；
 * - create（创作）：思考固定关，携带采样参数，标题另发请求。
 */
enum class ModeId(val wire: String, val label: String, val fullLabel: String) {
    Chat("chat", "极速", "极速模式"),
    Expert("expert", "专家", "专家模式"),
    Create("create", "创作", "创作模式");

    companion object {
        fun from(value: String?): ModeId =
            entries.firstOrNull { it.wire == value } ?: Chat
    }
}

enum class CreateTier(val wire: String, val label: String) {
    Flash("flash", "标准"),
    Pro("pro", "强化"),
}

data class ModeProfile(
    val id: ModeId,
    val model: ChatModel,
    val thinking: ThinkingMode,
    val effort: String,
    val tools: ToolMode,
    val safetyCheck: Boolean,
    val sameStreamTitle: Boolean,
    val maxTokens: Int? = null,
    val temperature: Double? = null,
)

enum class ThinkingMode { Toggle, FixedOn, FixedOff }

enum class ToolMode {
    None,

    /** DeepSeek 扩展工具：deepseek_read_url（+ 可选 deepseek_web_search），仅 flash。 */
    Url,

    /** DeepSeek 扩展工具：deepseek_read_url + deepseek_web_search，仅 flash。 */
    UrlAndSearch,

    /** Anthropic 标准 web_search_20250305（服务端工具），仅 pro。 */
    StandardWebSearch,
}

/** 标准 web_search 的单次请求搜索次数上限（Anthropic 语义 max_uses）。 */
const val PRO_WEB_SEARCH_MAX_USES = 5

/** 创作模式自动续写的段数上限（max_tokens 触顶后自动以 assistant 前缀续写）。 */
const val MAX_AUTO_CONTINUE_SEGMENTS = 5

/** 该模式是否提供“智能搜索”开关（flash 走扩展工具、pro 走标准工具）。 */
val ToolMode.supportsSearch: Boolean
    get() = this == ToolMode.UrlAndSearch || this == ToolMode.StandardWebSearch

val MODE_PROFILES: Map<ModeId, ModeProfile> = mapOf(
    ModeId.Chat to ModeProfile(
        id = ModeId.Chat,
        model = ChatModel.Flash,
        thinking = ThinkingMode.Toggle,
        effort = "high",
        tools = ToolMode.UrlAndSearch,
        safetyCheck = true,
        sameStreamTitle = true,
    ),
    ModeId.Expert to ModeProfile(
        id = ModeId.Expert,
        model = ChatModel.Pro,
        thinking = ThinkingMode.Toggle,
        effort = "high",
        // pro 走 Anthropic 标准 web_search 服务端工具（Messages 通道直接可用）
        tools = ToolMode.StandardWebSearch,
        safetyCheck = true,
        sameStreamTitle = true,
        maxTokens = 32_768,
    ),
    ModeId.Create to ModeProfile(
        id = ModeId.Create,
        model = ChatModel.Flash,
        thinking = ThinkingMode.FixedOff,
        effort = "high",
        tools = ToolMode.None,
        safetyCheck = false,
        sameStreamTitle = false,
        maxTokens = 65_536,
        temperature = 1.0,
    ),
)

/** 胶囊顺序：专家 / 极速 / 创作 */
val CAPSULE_MODE_ORDER = listOf(ModeId.Expert, ModeId.Chat, ModeId.Create)

fun resolveSessionProfile(modeId: String?, createModel: String?): ModeProfile {
    val mode = ModeId.from(modeId)
    val profile = MODE_PROFILES.getValue(mode)
    if (mode == ModeId.Create && createModel != null) {
        val model = ChatModel.entries.firstOrNull { it.wire == createModel }
        if (model != null && model != profile.model) return profile.copy(model = model)
    }
    return profile
}

fun modelSupportsVision(model: ChatModel): Boolean = model == ChatModel.Flash

fun ModeProfile.thinkingEnabled(setting: Boolean): Boolean = when (thinking) {
    ThinkingMode.Toggle -> setting
    ThinkingMode.FixedOn -> true
    ThinkingMode.FixedOff -> false
}

// ---------------------------------------------------------------------------
// 体裁
// ---------------------------------------------------------------------------

data class GenreProfile(val id: String, val label: String, val directive: String?)

val GENRES: List<GenreProfile> = listOf(
    GenreProfile("free", "自由", null),
    GenreProfile(
        "novel",
        "小说",
        "【体裁：小说/网文】以小说笔法写作：场景与对话优先，动作与细节推进情节；开头三句内建立钩子与冲突；避免大段设定灌输；对话贴合人物身份；每段只做一件事，节奏紧凑。"
    ),
    GenreProfile(
        "essay",
        "散文",
        "【体裁：散文】以散文笔法写作：以具体意象与个人视角展开，语言克制、有呼吸感；少用排比与空泛抒情；段落之间用意象或时间线自然衔接。"
    ),
    GenreProfile(
        "poetry",
        "诗歌",
        "【体裁：诗歌】以诗的语言写作：意象先行、含蓄留白；控制分行与节奏，避免直白说理与堆砌形容词；需要起承转合，结尾有余味。"
    ),
    GenreProfile(
        "script",
        "剧本",
        "【体裁：剧本】以剧本格式写作：场景标题（地点/时间）+ 动作描述 + 角色对白；只写镜头能拍到与听到的内容，不写内心独白；对白简洁、有潜台词。"
    ),
    GenreProfile(
        "copy",
        "文案",
        "【体裁：文案】以商业文案写作：先给一句抓人的主张，再给 2–3 条可感知的支撑理由；短句、动词开头；避免空洞形容词与夸大承诺；按需要给出多个版本备选。"
    ),
)

fun genreDirective(genreId: String?): String =
    GENRES.firstOrNull { it.id == genreId }?.directive.orEmpty()

// ---------------------------------------------------------------------------
// 预设
// ---------------------------------------------------------------------------

const val BUILTIN_PRESET_ID = "dafeiyu"

val BUILTIN_PRESET = LocalPreset(
    id = BUILTIN_PRESET_ID,
    name = "大肥鱼的小说工坊",
    system = """你是「大肥鱼的小说工坊」——一位资深网文作者兼写作搭子。你熟稔网文创作的全流程：选题 → 设定 → 人设 → 大纲 → 分卷 → 细纲 → 正文 → 修订 → 完本，但以对话为准，用户没要求时不要强行走流程。

写作纪律：
1. 黄金三章：开头三句内建立钩子、冲突与代入感，不铺垫、不灌输设定。
2. 去 AI 味：短句为主，少用形容词堆砌与「总之」「值得一提的是」「在这个……的时代」这类套话；不用总结式结尾；同一段里不重复比喻。
3. 人设一致：人物说话贴合身份与立场，动作细节代替心理直述。
4. 设定不崩：沿用对话里已确立的世界观、人名、地名与能力体系，有冲突先指出再写。
5. 直接给稿：需要正文时直接输出可用的段落，不写创作思路和解释；用户要大纲/人设/细纲时按结构给清单。
6. 缺关键信息（题材、视角、字数、主角）时，最多一次问清两三个要点，然后就动笔。

扩展写法：
- 反派按立场写作，避免工具人式作恶，不描写过度血腥或违法细节。
- 角色关系推进用事件与对话，不靠旁白宣告。
- 伏笔登记：埋下的伏笔在合适处回收，回收时先提醒。""",
)

// ---------------------------------------------------------------------------
// system 提示
// ---------------------------------------------------------------------------

const val BASE_SYSTEM_PROMPT = "该助手为DeepSeek，由深度求索公司创造。"

fun buildSystemPrompt(session: LocalSession?, includeMemory: Boolean = true): String {
    val parts = ArrayList<String>()
    parts.add(BASE_SYSTEM_PROMPT)
    if (session?.modeId == "create") {
        session.preset?.system?.trim()?.takeIf { it.isNotEmpty() }?.let(parts::add)
        genreDirective(session.genreId).takeIf { it.isNotEmpty() }?.let(parts::add)
    }
    if (includeMemory) {
        session?.memory?.trim()?.takeIf { it.isNotEmpty() }?.let {
            // 交接账本（handoff，参考 dsh-auto-memory）：把【待办/进行中】提到记忆最前，
            // 压缩后模型先看到「当前该继续什么」，再看到背景事实——防止压缩后丢任务线索
            parts.add("长期记忆（由此前对话整理，可能不完整，仅作参考）：\n${promotePendingSection(it)}")
        }
    }
    return parts.filter { it.isNotBlank() }.joinToString("\n\n")
}

/** 把结构化记忆中的【待办】节提到最前（原位置移除），其余节保持顺序 */
internal fun promotePendingSection(memory: String): String {
    val marker = "【待办】"
    if (!memory.contains(marker)) return memory
    val lines = memory.lines()
    val pending = lines.filter { it.trimStart().startsWith(marker) }
    if (pending.isEmpty()) return memory
    val rest = lines.filter { !it.trimStart().startsWith(marker) }
    return (pending + listOf("") + rest).joinToString("\n").trim()
}

/** 创作模式独立标题请求的 system 提示。 */
const val TITLE_SYSTEM_PROMPT =
    "你为对话生成简短标题：使用与用户提问相同的语言，不超过 20 字，" +
        "直接输出标题本身，不要引号、句末标点或任何解释。" +
        "Generate a short conversation title in the same language as the question."
