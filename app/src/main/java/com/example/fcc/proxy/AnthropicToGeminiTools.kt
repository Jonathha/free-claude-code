package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun applyGeminiTools(out: MutableMap<String, JsonElement>, req: JsonObject) {
    val tools = req["tools"] as? JsonArray
    if (!tools.isNullOrEmpty()) {
        val decls = tools.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
            val desc = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull
            val params = sanitizeSchemaForGemini(obj["input_schema"])
            buildJsonObject {
                put("name", name)
                if (desc != null) put("description", desc)
                if (params != null) put("parameters", params)
            }
        }
        if (decls.isNotEmpty()) {
            out["tools"] = buildJsonArray {
                add(buildJsonObject { put("functionDeclarations", JsonArray(decls)) })
            }
        }
    }
}
