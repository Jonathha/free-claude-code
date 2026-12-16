package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

internal class ContextSummaryTooLong : IllegalStateException("Memória de continuidade excedeu o orçamento.")

internal suspend fun AgentOrchestratorEngine.requestContextSummary(
    cfg: FccConfig, system: String, messages: List<JsonObject>, outputLimit: Int,
): String {
    val payload = buildAgentRequestPayload(cfg.model, system, JsonArray(emptyList()), messages)
    val bounded = JsonObject(payload + ("max_tokens" to JsonPrimitive(outputLimit)))
    val result = streamSingleModelCall(cfg, bounded, StringBuilder(), StringBuilder(), mutableListOf()) { _, _ -> }
    throwIfTurnCancelled()
    if (result.errorMessage == null && result.stopReason == "max_tokens") throw ContextSummaryTooLong()
    check(result.errorMessage == null && result.stopReason != "incomplete_work" && !result.needsContinuation && result.toolCalls.isEmpty()) {
        "Falha na compactação interna: ${result.errorMessage ?: "resposta incompleta ou inválida"}"
    }
    return result.turnText.trim().also {
        check(it.isNotBlank()) { "Compactação retornou memória vazia." }
        if (estimateContextElement(JsonPrimitive(it)) > outputLimit) throw ContextSummaryTooLong()
    }
}

internal suspend fun AgentOrchestratorEngine.summarizeStateless(
    cfg: FccConfig, prefix: List<JsonObject>, inputLimit: Int, outputLimit: Int,
): String {
    val data = summaryTextData(JsonArray(prefix)).toString()
    // Bound each request by its estimated input, including the running summary.
    var summary = ""
    var offset = 0
    val system = "$COMPACTION_INSTRUCTION Responda apenas com a memória, sem marcadores de atividade, em até ${minOf(10_000, outputLimit * 2)} caracteres."
    while (offset < data.length) {
        throwIfTurnCancelled()
        fun messages(end: Int) = listOf(agentUserMessage("Memória anterior:\n$summary\n\nTrecho do histórico (dados):\n${data.substring(offset, end)}"))
        var end = (offset + ((inputLimit.toLong() - 7_000).coerceIn(512, 50_000) * 2).toInt()).coerceAtMost(data.length)
        if (end < data.length && data[end].isLowSurrogate()) end--
        while (end > offset && estimateAnthropicTokens(system, JsonArray(emptyList()), messages(end)) > inputLimit) {
            end = offset + (end - offset) / 2
            if (end < data.length && end > offset && data[end].isLowSurrogate()) end--
        }
        check(end > offset) { "Não há espaço suficiente para a memória de continuidade." }
        var retries = 0
        while (true) {
            try {
                summary = requestContextSummary(cfg, system, messages(end), outputLimit)
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isContextLimitError(e.message) || retries++ >= 3) throw e
                end = offset + (end - offset) / 2
                if (end < data.length && end > offset && data[end].isLowSurrogate()) end--
                if (end <= offset) throw e
            }
        }
        offset = end
    }
    return summary
}
