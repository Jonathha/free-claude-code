package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun appendCodexImage(block: JsonObject, parts: MutableList<JsonElement>) {
    val src = block["source"] as? JsonObject ?: return
    val srcType = src["type"]?.jsonPrimitiveOrNull()?.contentOrNull
    val imageUrl = if (srcType == "base64") {
        val mime = src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/jpeg"
        val data = src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (data.isNotBlank()) "data:$mime;base64,$data" else ""
    } else {
        src["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    }
    if (imageUrl.isNotBlank()) {
        parts += buildJsonObject {
            put("type", "input_image")
            put("image_url", imageUrl)
        }
    }
}
