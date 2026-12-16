package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

internal fun applyOpenAiChatParams(
    out: MutableMap<String, JsonElement>,
    req: JsonObject,
    target: ModelTarget,
) {
    req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { out["max_tokens"] = JsonPrimitive(it) }
    req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["temperature"] = JsonPrimitive(it) }
    req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["top_p"] = JsonPrimitive(it) }
    req["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull?.let { out["stream"] = JsonPrimitive(it) }
    req["stop_sequences"]?.let { stops ->
        if (stops is JsonArray && stops.isNotEmpty()) out["stop"] = stops
    }
    applyOpenAiChatTools(out, req)
    applyOpenAiReasoning(out, req, target)
}
