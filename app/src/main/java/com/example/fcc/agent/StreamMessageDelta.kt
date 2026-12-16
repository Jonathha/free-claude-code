package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.handleMessageDelta(evt: JsonObject) {
    val delta = evt["delta"] as? JsonObject
    if (delta?.get(DEEPSEEK_TOOL_FORMAT_REJECTED) == JsonPrimitive(true)) {
        stopReason = DEEPSEEK_TOOL_FORMAT_REJECTED
        return
    }
    delta?.get("stop_reason")?.jsonPrimitiveOrNull()?.contentOrNull?.let { sr ->
        if (sr.isNotBlank()) stopReason = sr
    }
}
