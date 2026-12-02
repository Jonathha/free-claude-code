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
    val toolResultBlocks = mutableListOf<JsonObject>()
    for (toolCall in toolCalls) {
        throwIfTurnCancelled()
        toolResultBlocks += executeSingleToolCall(toolCall, state)
    }
    conversation += buildJsonObject {
        put("role", "user")
        put("content", JsonArray(toolResultBlocks))
    }
}
