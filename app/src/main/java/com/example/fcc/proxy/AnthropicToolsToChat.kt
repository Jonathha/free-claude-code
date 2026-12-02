package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun applyOpenAiChatTools(out: MutableMap<String, JsonElement>, req: JsonObject) {
    val tools = req["tools"] as? JsonArray
    if (!tools.isNullOrEmpty()) {
        val openAiTools = tools.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
            val desc = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull
            val params = obj["input_schema"] ?: buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {})
            }
            buildJsonObject {
                put("type", "function")
                put("function", buildJsonObject {
                    put("name", name)
                    if (desc != null) put("description", desc)
                    put("parameters", params)
                })
            }
        }
        if (openAiTools.isNotEmpty()) {
            out["tools"] = JsonArray(openAiTools)
        }
    }

    val toolChoice = req["tool_choice"] as? JsonObject
    if (toolChoice != null) {
        when (toolChoice["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "auto" -> out["tool_choice"] = JsonPrimitive("auto")
            "any" -> out["tool_choice"] = JsonPrimitive("required")
            "none" -> out["tool_choice"] = JsonPrimitive("none")
            "tool" -> toolChoice["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { name ->
                out["tool_choice"] = buildJsonObject {
                    put("type", "function")
                    put("function", buildJsonObject { put("name", name) })
                }
            }
        }
    }
}
