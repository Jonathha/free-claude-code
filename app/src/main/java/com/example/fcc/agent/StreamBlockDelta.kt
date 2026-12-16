package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.handleBlockDelta(evt: JsonObject) {
    val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
    val delta = evt["delta"] as? JsonObject ?: return
    when (delta["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
        "text_delta" -> applyTextDelta(delta)
        "thinking_delta" -> applyThinkingDelta(index, delta)
        "signature_delta" -> activeBlocks[index]?.takeIf { it.type == "thinking" }
            ?.signature?.append(delta["signature"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        "input_json_delta" -> applyInputDelta(index, delta)
    }
}
