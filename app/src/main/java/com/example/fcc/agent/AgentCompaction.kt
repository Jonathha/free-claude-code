package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun compactToolResultPayloads(current: MutableList<JsonObject>) {
    val protectFromIndex = (current.size - 4).coerceAtLeast(1)
    for (i in 1 until protectFromIndex) {
        val msg = current[i]
        val content = msg["content"] as? JsonArray ?: continue
        var changed = false
        val compactedBlocks = content.map { blockEl ->
            val block = blockEl as? JsonObject ?: return@map blockEl
            if (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "tool_result") {
                val out = block["content"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                if (out.length > 420) {
                    changed = true
                    buildJsonObject {
                        put("type", "tool_result")
                        block["tool_use_id"]?.let { put("tool_use_id", it) }
                        put("content", out.take(260) + "\n... [resultado anterior compactado: ${out.length} chars]")
                        block["is_error"]?.let { put("is_error", it) }
                    }
                } else {
                    block
                }
            } else {
                block
            }
        }
        if (changed) {
            current[i] = buildJsonObject {
                msg["role"]?.let { put("role", it) }
                put("content", JsonArray(compactedBlocks))
            }
        }
    }
}

internal fun parseProviderError(errBody: String): String? {
    if (errBody.isBlank()) return null
    return runCatching {
        val obj = WireTranslators.parseObject(errBody)
        (obj["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: obj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
    }.getOrNull()
}
