package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyThinkingDelta(index: Int, delta: JsonObject) {
    val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    turnThinking.append(chunk)
    thinkingText.append(chunk)
    activeBlocks[index]?.takeIf { it.type == "thinking" }?.let { block ->
        if (block.buffer.isEmpty() && activePublicActivityId == null) steps += AgentStepRecord(id = block.stepId, title = "Analisando", textOffset = visibleText.length)
        block.buffer.append(chunk)
    }
    publishDelta(AgentPhase.PLANNING_STEP, turnThinking.length)
}
