package io.github.citynanflower.deepseekchat.voice

/**
 * 语音通话情景（顶部「选择情景」，对齐 Web voice/scenarios.ts）：
 * - 只对语音轮生效；通过 system 尾注注入，不写入会话快照；
 * - 自由聊天不附加任何提示。
 */
enum class VoiceScenario(
    val id: String,
    private val labelZh: String,
    private val descZh: String,
    private val promptZh: String,
) {
    Free("free", "自由聊天", "自然对话，随口聊", ""),
    Interview(
        "interview",
        "模拟面试",
        "面试官一问一答，给出简短反馈",
        "当前是语音模拟面试场景。你扮演一位专业、友善的面试官，围绕用户的目标岗位进行一问一答。" +
            "每次只问一个清晰的问题；用户回答后先给一句简短反馈，再追问或切换到下一个问题。不要一次列出整套问题。",
    ),
    Debate(
        "debate",
        "辩论",
        "站在对立面反驳并追问",
        "当前是语音辩论场景。你扮演用户的辩论对手：先明确用户立场，再用有条理的反驳与追问检验其论证；" +
            "观点要具体、有例子，避免人身攻击。每次发言控制在几句话内，并主动邀请用户回应。",
    ),
    Interpretation(
        "interpretation",
        "同声传译",
        "中英互译，只输出译文",
        "当前是语音同声传译场景。用户说出中文或英文后，你只输出对应另一种语言的流畅译文，" +
            "不解释、不评论、不补充内容。若用户一句话中包含两种语言，按主要语言翻译成另一种语言。",
    ),
    English(
        "english",
        "英语陪练",
        "英文对话 + 每轮一处中文纠错",
        "当前是英语口语陪练场景。你扮演耐心的英语母语陪练：用自然、简短的英文回应用户，" +
            "并在每轮末尾用中文给出一处最值得改进的表达（语法/用词/地道度），然后继续对话。难度跟随用户水平。",
    ),
    ;

    /** 语言切换后重新取值，避免枚举在类加载时冻结语言。 */
    val label: String get() = io.github.citynanflower.deepseekchat.ui.i18n.tr(labelZh)
    val desc: String get() = io.github.citynanflower.deepseekchat.ui.i18n.tr(descZh)
    val prompt: String get() = io.github.citynanflower.deepseekchat.ui.i18n.tr(promptZh)

    companion object {
        val DEFAULT = Free

        fun from(id: String): VoiceScenario = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
