package com.example.fcc.agent

internal data class StreamTurnOutcome(
    val turnText: String,
    val turnThinking: String,
    val toolCalls: List<ParsedToolCall>,
    val stopReason: String,
    val errorMessage: String? = null,
    val workNotes: String = "",
    val nativeThinkingBlocks: List<kotlinx.serialization.json.JsonObject> = emptyList(),
    val protocolText: String? = null,
    val needsContinuation: Boolean = false,
    val targetRef: String? = null,
    val contextLimitTargetRef: String? = null,
    val nativeResearch: kotlinx.serialization.json.JsonArray = kotlinx.serialization.json.JsonArray(emptyList()),
    val pendingPublicFoci: List<String> = emptyList(),
)
