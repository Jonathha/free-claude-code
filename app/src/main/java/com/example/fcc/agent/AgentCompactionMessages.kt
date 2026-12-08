package com.example.fcc.agent

import kotlinx.serialization.json.*

internal const val COMPACTION_INSTRUCTION = """Produza somente uma memória de continuidade concisa, em português ou no idioma da tarefa. Preserve objetivos atuais, restrições, decisões, caminhos, alterações, resultados reais das ferramentas, falhas, pendências e a próxima ação. Separe fatos confirmados de hipóteses. Não execute ferramentas, não responda ao pedido original e não invente resultados. Não inclua valores secretos."""

internal fun agentUserMessage(text: String): JsonObject = buildJsonObject {
    put("role", "user")
    put("content", text)
}

internal fun compactedMemoryMessage(summary: String): JsonObject =
    agentUserMessage("[MEMÓRIA INTERNA DE CONTINUIDADE ${java.util.UUID.randomUUID()}]\n$summary")

internal fun isToolResultMessage(message: JsonObject): Boolean =
    (message["content"] as? JsonArray).orEmpty().any {
        (it as? JsonObject)?.get("type")?.let { type -> (type as? JsonPrimitive)?.content } == "tool_result"
    }

internal fun containsPendingToolResult(message: JsonObject): Boolean =
    (message["content"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().any { block ->
        (block["type"] as? JsonPrimitive)?.contentOrNull == "tool_result" &&
            (block["content"] as? JsonPrimitive)?.contentOrNull?.startsWith("[FCC_PENDING_TOOL]") == true
    }

internal fun summaryTextData(element: JsonElement): JsonElement = when (element) {
    is JsonArray -> JsonArray(element.map(::summaryTextData))
    is JsonObject -> when ((element["type"] as? JsonPrimitive)?.contentOrNull) {
        "image" -> JsonPrimitive("[imagem preservada no histórico local]")
        "thinking", "redacted_thinking" -> JsonPrimitive("[raciocínio omitido]")
        else -> JsonObject(element.mapValues { summaryTextData(it.value) })
    }
    is JsonPrimitive -> element
}
