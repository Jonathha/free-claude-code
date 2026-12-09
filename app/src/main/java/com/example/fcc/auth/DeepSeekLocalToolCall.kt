package com.example.fcc.auth

import kotlinx.serialization.json.*

internal data class DeepSeekLocalToolCall(val name: String, val arguments: JsonObject)

internal val DEEPSEEK_LOCAL_TOOLS = setOf(
    "get_environment_capabilities", "list_directory", "read_file", "write_file",
    "edit_file", "search_files", "fetch_url", "publish_preview", "inspect_device_info",
    "verify_arm64_binary_execution", "web_search", "update_tasks", "recall_execution",
    "git_clone", "request_secret", "list_saved_credentials", "run_subagent",
    "search_memory", "save_memory", "update_memory",
    com.example.fcc.agent.CONVERSATION_TITLE_TOOL,
)

internal fun deepSeekAdditionalSchemas(tools: JsonArray): List<JsonObject> =
    tools.filterIsInstance<JsonObject>().filter {
        (it["name"] as? JsonPrimitive)?.contentOrNull in DEEPSEEK_LOCAL_TOOLS &&
            it["input_schema"] is JsonObject
    }

internal fun parseDeepSeekAdditionalCall(frame: JsonObject, schemas: List<JsonObject>): DeepSeekLocalToolCall? {
    if (frame.keys != setOf("tool", "arguments")) return null
    val name = (frame["tool"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val args = frame["arguments"] as? JsonObject ?: return null
    val schema = schemas.firstOrNull { (it["name"] as? JsonPrimitive)?.contentOrNull == name }
        ?.get("input_schema") as? JsonObject ?: return null
    val nullableOptional = when (name) {
        "read_file" -> setOf("start_line", "end_line", "start_char")
        "edit_file" -> setOf("replace_all")
        "web_search" -> setOf("mode", "days", "provider")
        else -> emptySet()
    }
    val optionalNormalized = if (nullableOptional.any { args[it] == JsonNull })
        JsonObject(args.filterNot { (key, value) -> key in nullableOptional && value == JsonNull }) else args
    val normalized = if (name == "web_search") {
        val mode = (optionalNormalized["mode"] as? JsonPrimitive)?.takeIf { it.isString }
            ?.content?.trim()?.lowercase().orEmpty().ifEmpty { "web" }
        JsonObject(optionalNormalized.mapNotNull { (key, value) ->
            when {
                key == "days" && mode == "web" -> null
                key == "days" && value is JsonPrimitive && value.isString ->
                    key to (value.content.trim().toIntOrNull()?.let { JsonPrimitive(it) } ?: value)
                else -> key to value
            }
        }.toMap())
    } else optionalNormalized
    if (!matchesToolSchema(normalized, schema)) return null
    return DeepSeekLocalToolCall(name, normalized)
}

private fun matchesToolSchema(value: JsonElement, schema: JsonObject): Boolean =
    when ((schema["type"] as? JsonPrimitive)?.contentOrNull) {
        "object" -> {
            val obj = value as? JsonObject
            val props = schema["properties"] as? JsonObject
            val required = (schema["required"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            obj != null && required.all { it in obj } &&
                (props == null || obj.all { (key, v) ->
                    (props[key] as? JsonObject)?.let { matchesToolSchema(v, it) } == true
                })
        }
        "array" -> value is JsonArray && ((schema["items"] as? JsonObject)?.let { item ->
            value.all { matchesToolSchema(it, item) }
        } ?: true)
        "string" -> value is JsonPrimitive && value.isString
        "boolean" -> value is JsonPrimitive && !value.isString && value.booleanOrNull != null
        "integer" -> value is JsonPrimitive && !value.isString && value.longOrNull != null
        else -> true
    }
