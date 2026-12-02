package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal class StreamAccumulator(
    val toolExecutor: LocalToolExecutor,
    val visibleText: StringBuilder,
    val thinkingText: StringBuilder,
    val steps: MutableList<AgentStepRecord>,
    val emitProgress: (AgentPhase, String) -> Unit,
) {
    val turnText = StringBuilder()
    val turnThinking = StringBuilder()
    val toolCalls = mutableListOf<ParsedToolCall>()
    val activeBlocks = mutableMapOf<Int, StreamActiveBlock>()
    var lastFlushMs = 0L
    var separatedParagraphForTurn = false
    var stopReason = "end_turn"
    var errorMessage: String? = null

    fun handle(evt: JsonObject) {
        when (evt["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "content_block_start" -> handleBlockStart(evt)
            "content_block_delta" -> handleBlockDelta(evt)
            "content_block_stop" -> handleBlockStop(evt)
            "message_delta" -> handleMessageDelta(evt)
            "error" -> handleStreamError(evt)
        }
    }

    fun flushUnfinished() {
        activeBlocks.values.filter { it.type == "tool_use" }.forEach { unfinished ->
            toolCalls += unfinished.toParsedToolCall()
        }
    }

    fun toOutcome(): StreamTurnOutcome = StreamTurnOutcome(
        turnText = turnText.toString(),
        turnThinking = turnThinking.toString(),
        toolCalls = if (errorMessage != null) emptyList() else toolCalls,
        stopReason = stopReason,
        errorMessage = errorMessage,
    )
}
