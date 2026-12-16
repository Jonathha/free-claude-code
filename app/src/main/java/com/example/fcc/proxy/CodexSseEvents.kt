package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun CodexSseAccumulator.consumeEvent(obj: JsonObject) {
    when (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
        "response.output_text.delta" ->
            textBuf.append(obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        "response.reasoning_summary_text.delta" ->
            thinkBuf.append(obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        "response.output_item.added" -> handleItemAdded(obj)
        "response.function_call_arguments.delta" -> handleArgsDelta(obj)
        "response.output_item.done" -> handleItemDone(obj)
        "response.completed" -> handleCompleted(obj)
    }
}
