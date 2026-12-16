package com.example.fcc.agent

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    suspend fun finish(index: Int, prepared: PreparedAgentToolCall, result: ToolExecutionResult) {
        val annotated = state.research.annotate(prepared.call.name, prepared.call.input, result)
        // Preserve the exact protocol result for history reconstruction, separately from the public activity.
        val block = finishToolCall(prepared, result, state, annotated.output.takeIf { it != result.output })
        results[index] = if (annotated == result) block else buildToolResultBlock(prepared.call, annotated)
        if (prepared.call.producesInvestigationResult(result.ok)) state.hasInvestigationResult = true
        state.checkpoint(conversation + resultMessage())
    }
    if (toolCalls.size > 1 && toolCalls.all { it.name in PARALLEL_READ_TOOLS }) {
        val parallelism = if (toolCalls.any { it.name == "read_file" }) 1 else 2
        for (batch in toolCalls.indices.chunked(parallelism)) coroutineScope {
            throwIfTurnCancelled()
            val prepared = batch.map { prepareToolCall(toolCalls[it], state) }
            val work = prepared.map { item -> async { executePreparedTool(item.call) } }
            for ((offset, index) in batch.withIndex()) {
                finish(index, prepared[offset], work[offset].await())
            }
        }
    } else {
        for ((index, toolCall) in toolCalls.withIndex()) {
            throwIfTurnCancelled()
            if (toolCall.name == CONVERSATION_TITLE_TOOL) {
                // Keep the protocol result in the transcript, without a public step or activity file.
                results[index] = buildToolResultBlock(toolCall, executePreparedTool(toolCall))
                state.completedToolIds += toolCall.id
                state.checkpoint(conversation + resultMessage())
                continue
            }
            val prepared = prepareToolCall(toolCall, state)
            finish(index, prepared, executePreparedTool(toolCall))
        }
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

private val PARALLEL_READ_TOOLS = setOf("read_file", "list_directory", "search_files", "web_search")
