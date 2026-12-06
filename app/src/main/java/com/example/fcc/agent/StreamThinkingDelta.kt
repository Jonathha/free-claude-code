package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull

internal fun StreamAccumulator.applyThinkingDelta(index: Int, delta: JsonObject) {
    val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (chunk.isEmpty()) return
    turnThinking.append(chunk)
    thinkingText.append(chunk)
    activeBlocks[index]?.takeIf { it.type == "thinking" }?.let { block ->
        block.buffer.append(chunk)
        if (delta["fcc_public_summary"]?.jsonPrimitiveOrNull()?.booleanOrNull == true)
            block.isPublicSummary = true
        if (block.isPublicSummary && errorMessage == null &&
            chunk.any { it == '\n' || it == '.' || it == '!' || it == '?' })
            reportNativePublicActivity(block.buffer.toString(), complete = false)
    }
    publishDelta(AgentPhase.PLANNING_STEP, turnThinking.length)
}
