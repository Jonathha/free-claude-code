package com.example.fcc

import com.example.fcc.agent.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AgentRecoveryAndTasksTest {
    private fun call(path: String) = ParsedToolCall("id", "read_file", buildJsonObject {
        put("path", path)
    }, "step")

    @Test fun repeatedAndAlternatingBatchesStop() {
        val same = AgentLoopGuard()
        repeat(3) { assertFalse(same.isRepeated(listOf(call("a")))) }
        assertTrue(same.isRepeated(listOf(call("a"))))
        val alternating = AgentLoopGuard()
        repeat(5) { assertFalse(alternating.isRepeated(listOf(call(if (it % 2 == 0) "a" else "b")))) }
        assertTrue(alternating.isRepeated(listOf(call("b"))))
        val changing = AgentLoopGuard()
        repeat(10) { assertFalse(changing.isRepeated(listOf(call("file-$it")))) }
    }

    @Test fun pendingToolPlaceholderDoesNotHideRecoveryJournal() {
        val pending = pendingToolResult(call("a"))
        val real = buildToolResultBlock(call("b").copy(id = "confirmed"),
            ToolExecutionResult(true, "ok", stepTitle = "read"))
        val messages = listOf(buildJsonObject {
            put("role", "user")
            put("content", JsonArray(listOf(pending, real)))
        })
        assertEquals(setOf("confirmed"), coveredToolIds(messages))
    }

    private fun task(id: String, status: String, vararg deps: String) = buildJsonObject {
        put("id", id); put("title", id); put("status", status)
        put("depends_on", JsonArray(deps.map(::JsonPrimitive)))
    }

    @Test fun dependenciesMustBeCompleteAndAcyclic() {
        val good = JsonArray(listOf(task("a", "completed"), task("b", "in_progress", "a")))
        assertEquals(good, validateAgentTasks(good))
        val cycle = JsonArray(listOf(task("a", "pending", "b"), task("b", "pending", "a")))
        assertTrue(runCatching { validateAgentTasks(cycle) }.isFailure)
        val premature = JsonArray(listOf(task("a", "pending"), task("b", "completed", "a")))
        assertTrue(runCatching { validateAgentTasks(premature) }.isFailure)
    }
}
