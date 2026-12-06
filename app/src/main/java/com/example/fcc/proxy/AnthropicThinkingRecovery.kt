package com.example.fcc.proxy

import kotlinx.serialization.json.*

internal fun isAnthropicThinkingHistoryError(message: String): Boolean {
    val lower = message.lowercase()
    return "signature" in lower && ("thinking" in lower || "conversation" in lower) ||
        "thinking" in lower && "cannot be modified" in lower
}

internal fun withoutAnthropicThinkingHistory(request: JsonObject): JsonObject? {
    val messages = request["messages"] as? JsonArray ?: return null
    var changed = false
    val retained = messages.mapNotNull { item ->
        val message = item as? JsonObject ?: return@mapNotNull item
        if ((message["role"] as? JsonPrimitive)?.contentOrNull != "assistant") return@mapNotNull item
        val blocks = message["content"] as? JsonArray ?: return@mapNotNull item
        val rest = blocks.filterNot { block ->
            ((block as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull in
                setOf("thinking", "redacted_thinking")
        }
        if (rest.size == blocks.size) return@mapNotNull item
        changed = true
        if (rest.isEmpty()) null else JsonObject(message + ("content" to JsonArray(rest)))
    }
    return if (changed) JsonObject(request + ("messages" to JsonArray(retained))) else null
}
