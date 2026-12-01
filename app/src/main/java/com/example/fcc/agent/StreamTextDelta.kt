package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyTextDelta(delta: JsonObject) {
    val chunk = delta["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    if (!separatedParagraphForTurn && visibleText.isNotEmpty()) {
        val tail = visibleText.takeLast(2).toString()
        if (!tail.endsWith("\n\n") && !chunk.startsWith("\n")) {
            visibleText.append(if (tail.endsWith("\n")) "\n" else "\n\n")
        }
    }
    separatedParagraphForTurn = true
    turnText.append(chunk)
    visibleText.append(chunk)
    val now = System.currentTimeMillis()
    if (now - lastFlushMs >= 24L || visibleText.length <= 28) {
        lastFlushMs = now
        emitProgress(AgentPhase.STREAMING_FINAL, AgentPhase.STREAMING_FINAL.defaultLabel)
    }
}
