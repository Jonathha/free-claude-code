package com.example.fcc.agent

import kotlinx.serialization.json.*

internal fun projectMemoryToolCallIds(
    messages: List<JsonObject>, names: Set<String> = PROJECT_MEMORY_TOOLS,
): Set<String> =
    messages.flatMap { (it["content"] as? JsonArray).orEmpty() }
        .filterIsInstance<JsonObject>()
        .filter { it.stringValue("type") == "tool_use" && it.stringValue("name") in names }
        .mapNotNull { it.stringValue("id") }.toSet()

internal fun withoutProjectMemoryTools(messages: List<JsonObject>): List<JsonObject> {
    val ids = projectMemoryToolCallIds(messages)
    if (ids.isEmpty()) return messages
    return messages.mapNotNull { message ->
        val original = message["content"] as? JsonArray ?: return@mapNotNull message
        val remaining = original.filterNot { part ->
            val item = part as? JsonObject ?: return@filterNot false
            when (item.stringValue("type")) {
                "tool_use" -> item.stringValue("name") in PROJECT_MEMORY_TOOLS
                "tool_result" -> item.stringValue("tool_use_id") in ids
                else -> false
            }
        }
        when {
            remaining.size == original.size -> message
            remaining.isEmpty() -> null
            else -> JsonObject(message + ("content" to JsonArray(remaining)))
        }
    }
}

private fun JsonObject.stringValue(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
