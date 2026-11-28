package io.github.citynanflower.deepseekchat.local

import io.github.citynanflower.deepseekchat.chat.ContextRound
import io.github.citynanflower.deepseekchat.chat.getContextRounds
import io.github.citynanflower.deepseekchat.chat.isUsableReply
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 会话树 / 分支组合 / 上下文轮次的后端契约测试。
 *
 * 覆盖用户反馈过的场景：a/b/c 多轮 + 回答分支 + 提问分支 + 打断 + 继续生成。
 * 这些测试只依赖 shared 模块（JVM），不涉及 UI。
 */
class SessionTreeTest {

    private fun user(
        id: String,
        parent: String?,
        text: String,
        child: String? = null,
        createdAt: Long = 1_700_000_000_000,
    ) = LocalMessage(
        id = id,
        parentId = parent,
        role = "user",
        createdAt = createdAt,
        selectedChildId = child,
        content = text,
    )

    private fun assistant(
        id: String,
        parent: String?,
        text: String,
        child: String? = null,
        status: String = "done",
        stopReason: String? = null,
        usage: LocalUsage? = null,
        createdAt: Long = 1_700_000_001_000,
    ) = LocalMessage(
        id = id,
        parentId = parent,
        role = "assistant",
        createdAt = createdAt,
        selectedChildId = child,
        status = status,
        stopReason = stopReason,
        usage = usage,
        blocks = listOf(buildJsonObject { put("type", "text"); put("text", text) }),
    )

    private fun session(
        messages: List<LocalMessage>,
        root: String? = messages.firstOrNull()?.id,
        mode: String = "chat",
        memory: String? = null,
    ) = LocalSession(
        id = "s",
        title = "t",
        createdAt = 1_700_000_000_000,
        updatedAt = 1_700_000_100_000,
        modeId = mode,
        memory = memory,
        messages = messages,
        rootMessageId = root,
    )

    // ------------------------------------------------------------------
    // 1. 单链路径
    // ------------------------------------------------------------------

    @Test
    fun linearPathWalksFromRootToLeaf() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "2"),
                assistant("2", "1", "a1", child = "3"),
                user("3", "2", "q2", child = "4"),
                assistant("4", "3", "a2"),
            ),
        )
        assertEquals(listOf("1", "2", "3", "4"), s.visibleMessages().map { it.id })
    }

    // ------------------------------------------------------------------
    // 2. 回答分支：选中谁就显示谁，切换不改变其他层的选择
    // ------------------------------------------------------------------

    @Test
    fun assistantBranchesFollowSelectedChild() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "2a"),
                assistant("2a", "1", "a1-first"),
                assistant("2b", "1", "a1-second"),
            ),
        )
        assertEquals(listOf("1", "2a"), s.visibleMessages().map { it.id })

        val switched = s.withCurrent("2b")
        assertEquals(listOf("1", "2b"), switched.visibleMessages().map { it.id })
        // 目标节点必须清空自己的 selectedChildId（表示停留在它上面）
        assertNull(switched.messages.first { it.id == "2b" }.selectedChildId)
    }

    @Test
    fun switchDownStreamDoesNotDropUpstreamSelection() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "2a"),
                assistant("2a", "1", "a1"),
                assistant("2b", "1", "a1b"),
                user("3", "2a", "q2", child = "4a"),
                assistant("4a", "3", "a2"),
                assistant("4b", "3", "a2b"),
            ),
        )
        // 只切第二层的回答：第一层必须保持 2a
        val switched = s.withCurrent("4b")
        assertEquals(listOf("1", "2a", "3", "4b"), switched.visibleMessages().map { it.id })
        // 第一层未被触碰的旧选择保留在数据里
        assertEquals("2a", switched.messages.first { it.id == "1" }.selectedChildId)
    }

    // ------------------------------------------------------------------
    // 3. 提问分支（user 也有多个版本）
    // ------------------------------------------------------------------

    @Test
    fun questionBranchesAreIndependentPaths() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "2"),
                assistant("2", "1", "a1", child = "3a"),
                user("3a", "2", "q2-v1", child = "4a"),
                assistant("4a", "3a", "a2-v1"),
                user("3b", "2", "q2-v2", child = "4b"),
                assistant("4b", "3b", "a2-v2"),
            ),
        )
        assertEquals(listOf("1", "2", "3a", "4a"), s.visibleMessages().map { it.id })
        assertEquals(listOf("1", "2", "3b", "4b"), s.withCurrent("4b").visibleMessages().map { it.id })
        // 切提问版本后，回答版本跟着该提问自己的链走
        assertEquals(listOf("1", "2", "3b", "4b"), s.withCurrent("3b").visibleMessages().map { it.id })
    }

    // ------------------------------------------------------------------
    // 4. 组合分支：a/b/c 各层独立选择，形成一条路径
    // ------------------------------------------------------------------

    @Test
    fun deepCombinationIsThePathNotAFullMatrix() {
        // b 层两个回答（2a/2b）；c 层只在 2b 下有两个回答（4a/4b）
        val s = session(
            listOf(
                user("1", null, "qa", child = "2a"),
                assistant("2a", "1", "a1"),
                assistant("2b", "1", "a1b", child = "3"),
                user("3", "2b", "qb", child = "4a"),
                assistant("4a", "3", "a2"),
                assistant("4b", "3", "a2b"),
            ),
        )
        // 选 2a：路径在 2a 结束（2a 下没有 c 轮）
        assertEquals(listOf("1", "2a"), s.visibleMessages().map { it.id })
        // 选 2b 的第一个 c 回答
        assertEquals(listOf("1", "2b", "3", "4a"), s.withCurrent("4a").visibleMessages().map { it.id })
        // 选 2b 的第二个 c 回答
        assertEquals(listOf("1", "2b", "3", "4b"), s.withCurrent("4b").visibleMessages().map { it.id })
    }

    // ------------------------------------------------------------------
    // 5. selectedChildId 缺失时的兜底：取该节点下最新的子消息
    // ------------------------------------------------------------------

    @Test
    fun missingSelectionFallsBackToNewestChild() {
        val s = session(
            listOf(
                user("1", null, "q1", child = null),
                assistant("2a", "1", "old", createdAt = 1_700_000_001_000),
                assistant("2b", "1", "new", createdAt = 1_700_000_009_000),
            ),
        )
        assertEquals(listOf("1", "2b"), s.visibleMessages().map { it.id })
    }

    @Test
    fun danglingSelectionDoesNotCrash() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "gone"),
                assistant("2", "1", "a1"),
            ),
        )
        // 指向不存在的子消息：跳过悬空指针，落到兜底子消息
        assertEquals(listOf("1", "2"), s.visibleMessages().map { it.id })
    }

    // ------------------------------------------------------------------
    // 6. 异常数据：环 / 自指不能死循环
    // ------------------------------------------------------------------

    @Test
    fun cyclicParentChainIsGuarded() {
        val s = session(
            listOf(
                user("1", "2", "q1", child = "2"),
                assistant("2", "1", "a1", child = "1"),
            ),
            root = "1",
        )
        val visible = s.visibleMessages()
        assertTrue("环必须被 guard 截断", visible.size <= 3)
    }

    // ------------------------------------------------------------------
    // 7. 上下文轮次：打断 / 拒绝 / 模板 / 连续 assistant
    // ------------------------------------------------------------------

    @Test
    fun stoppedReplyWithTextCountsAsRound() {
        val rounds = getContextRounds(
            listOf(
                user("1", null, "q1"),
                assistant("2", "1", "partial", status = "stopped"),
            ),
        )
        assertEquals(1, rounds.size)
        assertEquals("2", rounds[0].reply.id)
    }

    @Test
    fun stoppedReplyWithoutTextDropsEntireRound() {
        val empty = LocalMessage(
            id = "2",
            parentId = "1",
            role = "assistant",
            createdAt = 1_700_000_001_000,
            status = "stopped",
            blocks = emptyList(),
        )
        val rounds = getContextRounds(listOf(user("1", null, "q1"), empty))
        assertTrue("无正文的打断回答不能组成一轮", rounds.isEmpty())
        assertFalse(isUsableReply(empty))
    }

    @Test
    fun refusalAndTemplateRepliesAreNotRounds() {
        val refusal = assistant("2", "1", "sorry", stopReason = "refusal")
        val template = LocalMessage(
            id = "4",
            parentId = "3",
            role = "assistant",
            createdAt = 1_700_000_001_000,
            status = "done",
            blocks = listOf(
                buildJsonObject { put("type", "text"); put("text", "提示"); put("isTemplate", true) },
            ),
        )
        val rounds = getContextRounds(
            listOf(
                user("1", null, "q1"), refusal,
                user("3", null, "q2"), template,
            ),
        )
        assertTrue(rounds.isEmpty())
    }

    @Test
    fun pairingSkipsOrphanAssistantWithoutBreakingFollowingRounds() {
        // 异常数据：assistant 后面直接跟 user（中间缺 reply），配对不能错位吞掉后面的轮次
        val rounds: List<ContextRound> = getContextRounds(
            listOf(
                user("1", null, "q1"),
                assistant("2", "1", "a1"),
                assistant("3", "2", "orphan"),
                user("4", "3", "q2"),
                assistant("5", "4", "a2"),
            ),
        )
        assertEquals(listOf("2", "5"), rounds.map { it.reply.id })
    }

    // ------------------------------------------------------------------
    // 8. 上下文统计：分支切换后的 measured 口径
    // ------------------------------------------------------------------

    private fun usage(input: Int, output: Int) = LocalUsage(inputTokens = input, outputTokens = output)

    @Test
    fun measuredContextIncludesAnchoredReplyOutput() {
        // 1/2 有 usage；3/4 是重新生成的第二版回答（无 usage）。
        // 选 4 时：当前上下文 = 2 的 input + 2 自己的正文 + user3 + 4 的正文
        val longAnswer = "这是一段比较长的回答内容，".repeat(20) // 约 240 字 ≈ 144 tokens
        val s = session(
            listOf(
                user("1", null, "q1", child = "2"),
                assistant("2", "1", longAnswer, child = "3", usage = usage(3_000, 500)),
                user("3", "2", "q2", child = "4"),
                assistant("4", "3", "answer-two"),
            ),
        )
        val u = analyzeSessionContext(s, ContextBudgetId.Daily, contextManagerEnabled = true)
        assertTrue("切到新回答时必须有服务端实测锚点", u.measured)
        // 3_000(实测) + 2 的正文估算(≈144) + user3 + 4 的正文，必须明显大于纯 input
        assertTrue("必须补上锚点回答自己的输出，实测=${u.contentTokens}", u.contentTokens > 3_100)
        assertTrue(u.contentTokens < 6_000)
    }

    @Test
    fun measuredIsDisabledWhenBudgetTrimsRounds() {
        // 极小的自定义预算 + 很长的历史 → 必然裁剪；此时实测集合与发送集合不一致，应回退估算
        val longText = "内容".repeat(4_000) // ≈ 4800 tokens
        val s = session(
            listOf(
                user("1", null, "q1", child = "2"),
                assistant("2", "1", longText, child = "3", usage = usage(20_000, 3_000)),
                user("3", "2", "q2", child = "4"),
                assistant("4", "3", longText),
                user("5", "4", "q3", child = "6"),
                assistant("6", "5", longText),
            ),
        )
        val u = analyzeSessionContext(
            s,
            ContextBudgetId.Conservative,
            contextManagerEnabled = true,
            limitsOverride = io.github.citynanflower.deepseekchat.context.customLimits(16),
        )
        assertTrue("必须发生裁剪", u.plan.droppedRounds > 0)
        assertFalse("裁剪后不能再用上一轮实测", u.measured)
        // 估算口径：contentTokens 必须与 plan.rounds 的估算一致（不含被裁轮次）
        val expected = u.systemTokens + u.toolTokens + u.plan.includedTokens
        assertEquals(expected, u.contentTokens)
    }

    @Test
    fun cumulativeUsageOnlyCountsCurrentBranch() {
        val s = session(
            listOf(
                user("1", null, "q1", child = "2a"),
                assistant("2a", "1", "a1", usage = usage(1_000, 100)),
                assistant("2b", "1", "a1b", usage = usage(9_000, 900)),
            ),
        )
        val u = analyzeSessionContext(s, ContextBudgetId.Daily, contextManagerEnabled = true)
        assertEquals(1_000, u.cumulativeUsage.inputTokens)
        assertEquals(100, u.cumulativeUsage.outputTokens)
        // 切到另一分支后，累计只跟随当前分支
        val u2 = analyzeSessionContext(
            s.withCurrent("2b"),
            ContextBudgetId.Daily,
            contextManagerEnabled = true,
        )
        assertEquals(9_000, u2.cumulativeUsage.inputTokens)
    }
}
