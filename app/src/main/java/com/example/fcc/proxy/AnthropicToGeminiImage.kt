package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun appendGeminiImagePart(block: JsonObject, parts: MutableList<JsonElement>) {
    val src = block["source"] as? JsonObject ?: return
    if (src["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "base64") return
    parts += buildJsonObject {
        put("inlineData", buildJsonObject {
            put("mimeType", src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/png")
            put("data", src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        })
    }
}
