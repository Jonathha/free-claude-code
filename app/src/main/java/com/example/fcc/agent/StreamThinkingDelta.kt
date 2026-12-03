package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyThinkingDelta(delta: JsonObject) {
    val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    turnThinking.append(chunk)
    thinkingText.append(chunk)
    publishDelta(AgentPhase.PLANNING_STEP, turnThinking.length)
}
