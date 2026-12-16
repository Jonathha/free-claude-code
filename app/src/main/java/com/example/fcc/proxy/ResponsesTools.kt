package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun applyResponsesTools(out: MutableMap<String, JsonElement>, req: JsonObject) {
    (req["tools"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { toolsArr ->
        val mapped = toolsArr.mapNotNull { tEl ->
            val t = tEl as? JsonObject ?: return@mapNotNull null
            if (t["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "function") return@mapNotNull null
            buildJsonObject {
                put("type", "function")
                put("function", buildJsonObject {
                    put("name", t["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null)
                    t["description"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { put("description", it) }
                    put("parameters", t["parameters"] ?: buildJsonObject { put("type", "object") })
                })
            }
        }
        if (mapped.isNotEmpty()) out["tools"] = JsonArray(mapped)
    }
}
