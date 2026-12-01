package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun anthropicResponseToGeminiImpl(anthResp: JsonObject): JsonObject {
    val contentBlocks = anthResp["content"]?.jsonArray.orEmpty()
    val parts = mutableListOf<JsonElement>()
    contentBlocks.forEach { el ->
        val obj = el as? JsonObject ?: return@forEach
        when (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "thinking" -> parts += buildJsonObject {
                put("thought", true)
                put("text", obj["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            }
            "text" -> parts += buildJsonObject {
                put("text", obj["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            }
            "tool_use" -> parts += buildJsonObject {
                put("functionCall", buildJsonObject {
                    put("name", obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                    put("args", obj["input"] ?: buildJsonObject {})
                })
            }
        }
    }
    val usage = anthResp["usage"]?.jsonObject
    val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    return buildJsonObject {
        put("candidates", buildJsonArray {
            add(buildJsonObject {
                put("content", buildJsonObject {
                    put("role", "model")
                    put("parts", kotlinx.serialization.json.JsonArray(parts))
                })
                put("finishReason", "STOP")
                put("index", 0)
            })
        })
        put("usageMetadata", buildJsonObject {
            put("promptTokenCount", inTok)
            put("candidatesTokenCount", outTok)
            put("totalTokenCount", inTok + outTok)
        })
    }
}
