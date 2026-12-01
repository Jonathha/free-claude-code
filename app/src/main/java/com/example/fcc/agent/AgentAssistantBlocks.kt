package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAssistantContentBlocks(
    text: String,
    thinking: String,
    toolCalls: List<ParsedToolCall>,
): JsonArray = buildJsonArray {
    if (thinking.isNotBlank()) {
        add(buildJsonObject {
            put("type", "thinking")
            put("thinking", thinking)
        })
    }
    if (text.isNotEmpty()) {
        add(buildJsonObject {
            put("type", "text")
            put("text", text)
        })
    }
    toolCalls.forEach { tc ->
        add(buildJsonObject {
            put("type", "tool_use")
            put("id", tc.id)
            put("name", tc.name)
            put("input", tc.input)
        })
    }
}

internal fun appendAssistantTurn(conversation: MutableList<JsonObject>, outcome: StreamTurnOutcome) {
    val assistantBlocks = buildAssistantContentBlocks(
        text = outcome.turnText,
        thinking = outcome.turnThinking,
        toolCalls = outcome.toolCalls,
    )
    if (assistantBlocks.isNotEmpty()) {
        conversation += buildJsonObject {
            put("role", "assistant")
            put("content", assistantBlocks)
        }
    }
}
