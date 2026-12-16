package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.handleBlockStop(evt: JsonObject) {
    val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
    val finished = activeBlocks.remove(index) ?: return
    if (finished.type == "thinking") {
        finishThinkingStep(finished)
        return
    }
    if (finished.type != "tool_use") return
    val call = finished.toParsedToolCall()
    if (call.name == CONVERSATION_TITLE_TOOL) {
        toolCalls += call
        return
    }
    val parsedArgs = call.input
    val (title, detail, iconKind) = toolExecutor.describePendingStep(finished.name, parsedArgs)
    val redact = toolExecutor.secretRedactor.snapshot()
    val idx = steps.indexOfFirst { it.id == finished.stepId }
    if (idx >= 0) {
        steps[idx] = steps[idx].copy(
            title = redact(title),
            detail = redact(detail),
            iconKind = iconKind,
        )
    }
    toolCalls += call
}
