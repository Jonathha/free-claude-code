package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyTextDelta(delta: JsonObject) {
    val chunk = delta["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    turnProtocolText.append(chunk)
    publicActivityParser.accept(chunk, ::appendVisibleText, ::reportPublicActivity,
        ::updatePublicActivity, { finishPublicActivity() }, ::appendWorkNotes)
}

internal fun StreamAccumulator.appendVisibleText(chunk: String) {
    if (chunk.isEmpty()) return
    if (chunk.isNotBlank()) finishPublicActivity()
    if (!separatedParagraphForTurn && visibleText.isNotEmpty()) {
        val tail = visibleText.takeLast(2).toString()
        if (!tail.endsWith("\n\n") && !chunk.startsWith("\n")) {
            visibleText.append(if (tail.endsWith("\n")) "\n" else "\n\n")
        }
    }
    separatedParagraphForTurn = true
    turnText.append(chunk)
    visibleText.append(chunk)
    publishDelta(if (publicActivityParser.isIntermediateText(canCarryDeepSeekActivity))
        AgentPhase.CONTINUING_TASK else AgentPhase.STREAMING_FINAL, turnText.length)
}
