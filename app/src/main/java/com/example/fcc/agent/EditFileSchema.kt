package com.example.fcc.agent

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun editFileSchema() = buildJsonObject {
    put("name", "edit_file")
    put("description", "Substitui um trecho exato de um arquivo previamente lido, sem reescrever o restante. Se o trecho não for único, inclua mais contexto.")
    put("input_schema", buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            for (key in listOf("path", "old_string", "new_string")) {
                put(key, buildJsonObject { put("type", "string") })
            }
            put("replace_all", buildJsonObject { put("type", "boolean") })
        })
        put("required", buildJsonArray {
            for (key in listOf("path", "old_string", "new_string")) add(JsonPrimitive(key))
        })
    })
}
