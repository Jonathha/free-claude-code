package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val DEEPSEEK_TOOL_FORMAT_REPAIR_REQUEST = "fcc_deepseek_tool_format_repair"
internal const val DEEPSEEK_TOOL_FORMAT_REJECTED = "fcc_deepseek_tool_format_rejected"
internal const val DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT =
    "A última chamada de ferramenta foi rejeitada antes da execução. Reformule só essa chamada " +
        "com o identificador atual e JSON válido em uma linha. Não repita ação que já executou, " +
        "não mude o escopo do pedido e não declare a ferramenta concluída sem resultado."
internal const val DEEPSEEK_TOOL_FORMAT_FAILURE =
    "Não consegui corrigir a chamada da ferramenta. Nenhum comando dessa tentativa foi executado."

internal fun isDeepSeekToolFormatRepair(request: JsonObject): Boolean =
    request[DEEPSEEK_TOOL_FORMAT_REPAIR_REQUEST] == JsonPrimitive(true)

internal fun appendDeepSeekToolFormatRepair(turns: MutableList<JsonObject>) {
    turns += buildJsonObject {
        put("role", "user")
        put("content", DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT)
    }
}

internal fun ParsedToolCall.toolRepairSignature(): Pair<String, JsonObject> =
    name to if (name == "run_terminal_command") JsonObject(input - "description") else input
