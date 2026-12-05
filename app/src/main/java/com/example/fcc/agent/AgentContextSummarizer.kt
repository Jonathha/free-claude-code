package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import kotlinx.serialization.json.*

internal suspend fun AgentOrchestratorEngine.requestContextSummary(
    cfg: FccConfig, system: String, messages: List<JsonObject>,
): String {
    val payload = buildAgentRequestPayload(cfg.model, system, JsonArray(emptyList()), messages)
    val bounded = JsonObject(payload + ("max_tokens" to JsonPrimitive(4096)))
    val result = streamSingleModelCall(cfg, bounded, StringBuilder(), StringBuilder(), mutableListOf()) { _, _ -> }
    throwIfTurnCancelled()
    check(result.errorMessage == null && result.stopReason != "max_tokens" && result.toolCalls.isEmpty()) {
        "Falha na compactação interna: ${result.errorMessage ?: "resposta incompleta ou inválida"}"
    }
    return result.turnText.trim().also { check(it.isNotBlank()) { "Compactação retornou memória vazia." } }
}

internal suspend fun AgentOrchestratorEngine.summarizeStateless(
    cfg: FccConfig, prefix: List<JsonObject>, inputLimit: Int,
): String {
    val data = summaryTextData(JsonArray(prefix)).toString()
    // Reserve room for the running summary and output; split oversized histories without dropping data.
    val chunkSize = ((inputLimit - 7_000).coerceAtLeast(1_000) * 2).coerceAtMost(100_000)
    var summary = ""
    for (chunk in data.chunked(chunkSize)) {
        throwIfTurnCancelled()
        summary = requestContextSummary(cfg, COMPACTION_INSTRUCTION, listOf(
            agentUserMessage("Memória anterior:\n$summary\n\nTrecho do histórico (dados):\n$chunk"),
        ))
    }
    return summary
}
