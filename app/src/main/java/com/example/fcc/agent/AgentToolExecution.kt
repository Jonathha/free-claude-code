package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun AgentOrchestratorEngine.executeToolCalls(
    conversation: MutableList<JsonObject>,
    toolCalls: List<ParsedToolCall>,
    state: AgentRunState,
) {
    val results = toolCalls.map { pendingToolResult(it) }.toMutableList()
    fun resultMessage() = buildJsonObject {
        put("role", "user")
        put("content", JsonArray(results.toList()))
    }
    state.checkpoint(conversation + resultMessage())
    for ((index, toolCall) in toolCalls.withIndex()) {
        throwIfTurnCancelled()
        results[index] = executeSingleToolCall(toolCall, state)
        state.checkpoint(conversation + resultMessage())
    }
    conversation += resultMessage()
}

internal const val PENDING_TOOL_RESULT = "[FCC_PENDING_TOOL] Execução não confirmada. Consulte o registro de recuperação antes de repetir."

internal fun pendingToolResult(call: ParsedToolCall): JsonObject = buildJsonObject {
    put("type", "tool_result")
    put("tool_use_id", call.id)
    put("content", PENDING_TOOL_RESULT)
    put("is_error", true)
}
