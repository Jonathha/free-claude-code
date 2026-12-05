package com.example.fcc.agent

import kotlinx.serialization.json.*

internal fun coveredToolIds(messages: List<JsonObject>): Set<String> =
    messages.flatMap { (it["content"] as? JsonArray).orEmpty() }
        .mapNotNull { block ->
            val obj = block as? JsonObject
            if ((obj?.get("type") as? JsonPrimitive)?.contentOrNull == "tool_result" &&
                (obj?.get("content") as? JsonPrimitive)?.contentOrNull != PENDING_TOOL_RESULT)
                (obj?.get("tool_use_id") as? JsonPrimitive)?.contentOrNull else null
        }.toSet()

internal fun recoveryNote(events: List<AgentActivityDetail>): JsonObject? {
    if (events.isEmpty()) return null
    return agentUserMessage(buildString {
        appendLine("[REGISTRO INTERNO DE RECUPERAÇÃO]")
        appendLine("Estas atividades foram registradas antes da interrupção. Não repita efeitos confirmados. Verifique o estado dos efeitos não confirmados antes de executar novamente.")
        for (event in events.takeLast(30)) {
            appendLine("${event.toolName}: ${event.title} (${event.status})")
            appendLine("Solicitação: ${event.request.take(1_000)}")
            appendLine(if (event.status == AgentStepStatus.RUNNING) "Resultado não confirmado."
                else "Resultado: ${event.result.take(2_000)}")
        }
    })
}
