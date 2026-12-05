package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.compactActiveConversation(
    system: String, tools: JsonArray, conversation: MutableList<JsonObject>, state: AgentRunState,
) {
    val cfg = configProvider()
    val budget = contextBudget(cfg, maxEstimatedContextTokens)
    val estimated = estimateAnthropicTokens(system, tools, conversation) +
        if (budget.deepSeekWeb) conversation.count { it["role"]?.toString() == "\"user\"" } * 250 else 0
    if (estimated <= budget.inputLimit) return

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
    check(split > 0) { "Uma única entrada excede o contexto disponível; reduza ou divida o conteúdo." }
    val recent = conversation.drop(split)
    val prefix = conversation.take(split)
    val summary = if (budget.deepSeekWeb) {
        // The existing remote session receives only its new turns and this private request.
        requestContextSummary(cfg, system, conversation + agentUserMessage(COMPACTION_INSTRUCTION))
    } else summarizeStateless(cfg, prefix, budget.inputLimit)
    val next = listOf(compactedMemoryMessage(summary)) + recent
    check(estimateAnthropicTokens(system, tools, next) <= budget.inputLimit) {
        "A memória compactada ainda excede o limite do modelo."
    }
    // Persist the unmodified original before replacing the active context.
    state.archive(conversation)
    // Commit the new context only after the next model call succeeds.
    conversation.clear()
    conversation.addAll(next)
    logBuffer.info("Agent", "Contexto compactado; aguardando confirmação da próxima chamada.")
}
