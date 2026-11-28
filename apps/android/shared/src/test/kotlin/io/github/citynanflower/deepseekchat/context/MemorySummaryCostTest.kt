package io.github.citynanflower.deepseekchat.context

import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.LocalUsage
import org.junit.Test
import org.junit.Assert.assertEquals


class MemorySummaryCostTest {
    private fun msg(id: String, out: Int, input: Int) = LocalMessage(
        id = id, role = "assistant", createdAt = 1L, parentId = null,
        status = "done", usage = LocalUsage(inputTokens = input, outputTokens = out),
    )

    @Test
    fun summaryUsageNotCountedIntoCumulative() {
        val session = LocalSession(
            id = "s", createdAt = 1L, updatedAt = 1L, modeId = "chat",
            messages = listOf(
                LocalMessage(id = "u1", role = "user", createdAt = 1L, content = "hi", selectedChildId = "a1"),
                msg("a1", out = 1000, input = 2000).copy(parentId = "u1"),
            ),
            memory = "summary text",
            memorySummaryUsage = LocalUsage(inputTokens = 500, outputTokens = 300),
        )
        val usage = analyzeSessionContext(session, ContextBudgetId.Conservative, true)
        assertEquals(2000, usage.cumulativeUsage.inputTokens)
        assertEquals(1000, usage.cumulativeUsage.outputTokens)
    }

    @Test
    fun noSummaryUsageUnchanged() {
        val session = LocalSession(
            id = "s", createdAt = 1L, updatedAt = 1L, modeId = "chat",
            messages = listOf(
                LocalMessage(id = "u1", role = "user", createdAt = 1L, content = "hi", selectedChildId = "a1"),
                msg("a1", out = 1000, input = 2000).copy(parentId = "u1"),
            ),
        )
        val usage = analyzeSessionContext(session, ContextBudgetId.Conservative, true)
        assertEquals(2000, usage.cumulativeUsage.inputTokens)
        assertEquals(1000, usage.cumulativeUsage.outputTokens)
    }
}
