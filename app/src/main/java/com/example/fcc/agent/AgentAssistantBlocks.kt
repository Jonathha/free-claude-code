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
    nativeThinkingBlocks: List<JsonObject> = emptyList(),
): JsonArray = buildJsonArray {
    if (nativeThinkingBlocks.isNotEmpty()) nativeThinkingBlocks.forEach { add(it) }
    else if (thinking.isNotBlank()) {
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
        text = outcome.protocolText ?: if (outcome.workNotes.isBlank()) outcome.turnText else buildString {
            append("[[FCC_WORK_BEGIN]]\n").append(outcome.workNotes.trimEnd())
            append("\n[[FCC_WORK_END]]\n").append(outcome.turnText)
        },
        thinking = outcome.turnThinking,
        toolCalls = outcome.toolCalls,
        nativeThinkingBlocks = outcome.nativeThinkingBlocks,
    )
    if (assistantBlocks.isNotEmpty()) {
        conversation += buildJsonObject {
            put("role", "assistant")
            put("content", assistantBlocks)
        }
    }
}
