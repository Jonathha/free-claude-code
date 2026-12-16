package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun convertResponsesInput(input: JsonElement?): List<JsonElement> {
    val messagesOut = mutableListOf<JsonElement>()
    when (input) {
        is JsonPrimitive -> messagesOut += buildJsonObject {
            put("role", "user")
            put("content", input.contentOrNull.orEmpty())
        }
        is JsonArray -> {
            for (itemEl in input) {
                val item = itemEl as? JsonObject ?: continue
                when (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                    "function_call_output" -> {
                        messagesOut += buildJsonObject {
                            put("role", "tool")
                            put("tool_call_id", item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                            put("content", extractAnthropicSystemText(item["output"]))
                        }
                    }
                    "function_call" -> {
                        messagesOut += buildJsonObject {
                            put("role", "assistant")
                            put("content", JsonNull)
                            put("tool_calls", buildJsonArray {
                                add(buildJsonObject {
                                    put("id", item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                                    put("type", "function")
                                    put("function", buildJsonObject {
                                        put("name", item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                                        put("arguments", item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}")
                                    })
                                })
                            })
                        }
                    }
                    else -> {
                        val role = item["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
                        val txt = extractAnthropicSystemText(item["content"])
                        messagesOut += buildJsonObject {
                            put("role", role)
                            put("content", txt)
                        }
                    }
                }
            }
        }
        else -> {}
    }
    return messagesOut
}
