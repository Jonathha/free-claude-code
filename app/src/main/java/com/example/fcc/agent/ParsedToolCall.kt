package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import kotlinx.serialization.json.JsonObject

internal data class ParsedToolCall(
    val id: String,
    val name: String,
    val input: JsonObject,
    val stepId: String,
    val validationError: String? = null,
)

internal fun StreamActiveBlock.toParsedToolCall(unfinished: Boolean = false): ParsedToolCall {
    val rawJson = buffer.toString().trim()
    val parsedArgs = if (rawJson.isBlank()) JsonObject(emptyMap())
        else runCatching { WireTranslators.parseObject(rawJson) }.getOrNull()
    val error = when {
        unfinished -> "Chamada de ferramenta interrompida antes de concluir os argumentos."
        parsedArgs == null -> "Argumentos JSON inválidos. Envie um objeto JSON válido."
        else -> null
    }
    return ParsedToolCall(id, name, parsedArgs ?: JsonObject(emptyMap()), stepId, error)
}
