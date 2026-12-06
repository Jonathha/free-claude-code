package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.compactActiveConversation(
    system: String, tools: JsonArray, conversation: MutableList<JsonObject>, state: AgentRunState,
    instructionBlocks: List<String> = emptyList(),
) {
    val cfg = configProvider()
    val budget = contextBudget(cfg, maxEstimatedContextTokens)
    val systemForBudget = (listOf(system) + instructionBlocks).joinToString("\n")
    val estimated = estimateAnthropicTokens(systemForBudget, tools, conversation) +
        if (budget.deepSeekWeb) conversation.count { it["role"]?.toString() == "\"user\"" } * 250 else 0
    val trigger = budget.inputLimit - minOf(4_000, budget.inputLimit / 12)
    if (estimated <= trigger) return

    // Keep a recent suffix and never separate a tool result from its assistant call.
    var split = conversation.size - 1
    if (split > 0 && isToolResultMessage(conversation[split])) split--
    val retain = (budget.inputLimit / 5).coerceIn(2_000, 24_000)
    while (split > 1) {
        var candidate = split - 1
        if (candidate > 0 && isToolResultMessage(conversation[candidate])) candidate--
        if (candidate == 0 || estimateAnthropicTokens("", JsonArray(emptyList()), conversation.drop(candidate)) > retain) break
        split = candidate
    }
    if (split <= 0 && estimated <= budget.inputLimit) return
    check(split > 0) { "Uma única entrada excede o contexto disponível; reduza ou divida o conteúdo." }
    val recent = conversation.drop(split)
    val prefix = withoutProjectMemoryTools(conversation.take(split))
    val next = try {
        val summary = if (budget.deepSeekWeb) {
            try {
                requestContextSummary(cfg, system, withoutProjectMemoryTools(conversation) + agentUserMessage(COMPACTION_INSTRUCTION))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logBuffer.warn("Agent", "Compactação remota indisponível; tentando resumo independente.")
                summarizeStateless(cfg, prefix, budget.inputLimit)
            }
        } else summarizeStateless(cfg, prefix, budget.inputLimit)
        val replacement = listOf(compactedMemoryMessage(summary)) + recent
        check(estimateAnthropicTokens(systemForBudget, tools, replacement) <= budget.inputLimit) {
            "A memória compactada ainda excede o limite do modelo."
        }
        replacement
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (estimated > budget.inputLimit) throw e
        logBuffer.warn("Agent", "Compactação antecipada falhou; contexto original preservado.")
        return
    }
    // Persist the unmodified original before replacing the active context.
    state.archive(conversation)
    // Commit the new context only after the next model call succeeds.
    conversation.clear()
    conversation.addAll(next)
    logBuffer.info("Agent", "Contexto compactado; aguardando confirmação da próxima chamada.")
}
