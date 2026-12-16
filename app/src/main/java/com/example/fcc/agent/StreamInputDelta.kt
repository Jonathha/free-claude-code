package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.applyInputDelta(index: Int, delta: JsonObject) {
    val partial = delta["partial_json"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (partial.isNotEmpty()) {
        activeBlocks[index]?.buffer?.append(partial)
    }
}
