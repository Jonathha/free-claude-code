package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun projectOlderCompletedToolResults(messages: List<JsonObject>): List<JsonObject> {
    fun JsonObject.text(key: String): String? =
        this[key]?.jsonPrimitiveOrNull()?.takeIf { it.isString }?.contentOrNull
    fun JsonObject.typedBlocks(type: String): List<JsonObject> =
        (this["content"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .filter { it.text("type") == type }

    val complete = (1 until messages.size).filter { index ->
        val response = messages[index]
        val call = messages[index - 1]
        if (response.text("role") != "user" || call.text("role") != "assistant") return@filter false
        val results = response.typedBlocks("tool_result")
        if (results.isEmpty() || containsPendingToolResult(response)) {
            return@filter false
        }
        val calls = call.typedBlocks("tool_use")
        if (calls.any { it.text("name") in PROJECT_MEMORY_TOOLS }) return@filter false
        val ids = calls.mapNotNull { it.text("id") }.toSet()
        val resultIds = results.mapNotNull { it.text("tool_use_id") }.toSet()
        ids.isNotEmpty() && ids == resultIds && ids.size == calls.size && resultIds.size == results.size
    }
    if (complete.size < 2) return messages

    // Preserve the latest completed batch verbatim and never take apart call/result pairs.
    val eligible = complete.dropLast(1).toSet()
    var changed = false
    val projected = messages.mapIndexed { index, message ->
        if (index !in eligible) return@mapIndexed message
        val content = message["content"] as? JsonArray ?: return@mapIndexed message
        val blocks = content.map { value ->
            val block = value as? JsonObject ?: return@map value
            if (block.text("type") != "tool_result") return@map value
            val out = block.text("content") ?: return@map value
            if (out.length <= 1_200) return@map value
            changed = true
            val start = out.take(480).dropLastWhile { it.isHighSurrogate() }
            val end = out.takeLast(160).dropWhile { it.isLowSurrogate() }
            val excerpt = "$start\n… [resultado anterior abreviado para caber no contexto]\n$end"
            JsonObject(block + ("content" to JsonPrimitive(excerpt)))
        }
        if (blocks == content) message else JsonObject(message + ("content" to JsonArray(blocks)))
    }
    return if (changed) projected else messages
}

internal fun parseProviderError(errBody: String): String? {
    if (errBody.isBlank()) return null
    return runCatching {
        val obj = WireTranslators.parseObject(errBody)
        (obj["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: obj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
    }.getOrNull()
}
