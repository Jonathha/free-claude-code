package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun joinBlockText(contentBlocks: List<JsonElement>): String =
    contentBlocks
        .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "text" }
        .joinToString("") { (it as JsonObject)["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty() }

internal fun joinBlockThinking(contentBlocks: List<JsonElement>): String =
    contentBlocks
        .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "thinking" }
        .joinToString("") { (it as JsonObject)["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty() }

internal fun mapBlockToolCalls(contentBlocks: List<JsonElement>): List<JsonObject> =
    contentBlocks
        .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "tool_use" }
        .map {
            val obj = it as JsonObject
            buildJsonObject {
                put("id", obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                put("type", "function")
                put("function", buildJsonObject {
                    put("name", obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                    put("arguments", obj["input"]?.toString() ?: "{}")
                })
            }
        }
