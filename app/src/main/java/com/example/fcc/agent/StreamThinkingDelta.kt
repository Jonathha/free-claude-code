package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyThinkingDelta(delta: JsonObject) {
    val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    turnThinking.append(chunk)
    thinkingText.append(chunk)
    val now = System.currentTimeMillis()
    if (now - lastFlushMs >= 45L) {
        lastFlushMs = now
        emitProgress(AgentPhase.PLANNING_STEP, AgentPhase.PLANNING_STEP.defaultLabel)
    }
}
