package com.example.fcc.proxy

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

internal fun sanitizeSchemaForGemini(schema: JsonElement?): JsonElement? {
    if (schema == null || schema is JsonNull) return null
    if (schema !is JsonObject) return schema
    val out = linkedMapOf<String, JsonElement>()
    schema.forEach { (k, v) ->
        when (k) {
            "\$schema", "additionalProperties", "default" -> {}
            "properties" -> if (v is JsonObject) {
                val props = linkedMapOf<String, JsonElement>()
                v.forEach { (pk, pv) -> sanitizeSchemaForGemini(pv)?.let { props[pk] = it } }
                out["properties"] = JsonObject(props)
            }
            "items" -> sanitizeSchemaForGemini(v)?.let { out["items"] = it }
            else -> out[k] = v
        }
    }
    return JsonObject(out)
}
