package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal fun chatToolCallsToResponseItems(msg: JsonObject?): List<JsonElement> {
    val items = mutableListOf<JsonElement>()
    (msg?.get("tool_calls") as? JsonArray)?.forEach { tcEl ->
        val tc = tcEl as? JsonObject ?: return@forEach
        val fn = tc["function"] as? JsonObject ?: return@forEach
        items += buildJsonObject {
            put("id", "fc_${UUID.randomUUID().toString().take(12)}")
            put("type", "function_call")
            put("status", "completed")
            put("call_id", tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
            put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
            put("arguments", fn["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}")
        }
    }
    return items
}
