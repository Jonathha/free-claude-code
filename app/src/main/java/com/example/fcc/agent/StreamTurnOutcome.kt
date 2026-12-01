package com.example.fcc.agent

internal data class StreamTurnOutcome(
    val turnText: String,
    val turnThinking: String,
    val toolCalls: List<ParsedToolCall>,
    val stopReason: String,
    val errorMessage: String? = null,
)
