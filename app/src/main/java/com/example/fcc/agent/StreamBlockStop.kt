package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.handleBlockStop(evt: JsonObject) {
    val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
    val finished = activeBlocks.remove(index) ?: return
    if (finished.type != "tool_use") return
    val rawJson = finished.buffer.toString().trim()
    val parsedArgs = if (rawJson.isBlank()) {
        JsonObject(emptyMap())
    } else {
        runCatching { WireTranslators.parseObject(rawJson) }
            .getOrElse { JsonObject(emptyMap()) }
    }
    val (title, detail, iconKind) = toolExecutor.describePendingStep(finished.name, parsedArgs)
    val idx = steps.indexOfFirst { it.id == finished.stepId }
    if (idx >= 0) {
        steps[idx] = steps[idx].copy(
            title = title,
            detail = detail,
            iconKind = iconKind,
        )
    }
    toolCalls += ParsedToolCall(
        id = finished.id,
        name = finished.name,
        input = parsedArgs,
        stepId = finished.stepId,
    )
}
