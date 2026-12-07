package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.compactActiveConversation(
    system: String, tools: JsonArray, conversation: MutableList<JsonObject>, state: AgentRunState,
    instructionBlocks: List<String> = emptyList(),
    force: Boolean = false,
): Boolean {
    val cfg = configProvider()
    val budget = contextBudget(cfg, maxEstimatedContextTokens)
    val systemForBudget = (listOf(system) + instructionBlocks).joinToString("\n")
    val repeatedWebCost = if (budget.deepSeekWeb) {
        val followUp = buildDeepSeekWebFollowUp(listOf("user" to ""),
            instructionBlocks = instructionBlocks.filter { it != AGENT_EFFORT_GUIDE })
        estimateAnthropicTokens(followUp, JsonArray(emptyList()), emptyList()) + 250
    } else 0
    fun estimate(messages: List<JsonObject>): Long = estimateAnthropicTokens(systemForBudget, tools, messages).toLong() +
        repeatedWebCost.toLong() * (messages.count { it["role"]?.toString() == "\"user\"" } - 1).coerceAtLeast(0)
    val estimated = estimate(conversation)
    val trigger = budget.inputLimit - minOf(4_000, budget.inputLimit / 12)
    if (!force && estimated <= trigger) return false

    // Keep a recent suffix and never separate a tool result from its assistant call.
    var split = conversation.size - 1
    if (split > 0 && isToolResultMessage(conversation[split])) split--
    val retain = (budget.inputLimit / (if (force) 10 else 5)).coerceIn(2_000, 24_000)
    while (split > 1) {
        var candidate = split - 1
        if (candidate > 0 && isToolResultMessage(conversation[candidate])) candidate--
        if (candidate == 0 || estimateAnthropicTokens("", JsonArray(emptyList()), conversation.drop(candidate)) > retain) break
        split = candidate
    }
    if (split <= 0 && (force || estimated <= budget.inputLimit)) return false
    check(split > 0) { "Uma única entrada excede o contexto disponível; reduza ou divida o conteúdo." }
    val recent = conversation.drop(split)
    val prefix = withoutProjectMemoryTools(conversation.take(split))
    val next = try {
        // Independent summaries never extend or replace the original remote chat.
        val summaryLimit = if (force) (budget.inputLimit * 3L / 4).toInt() else budget.inputLimit
        val summary = summarizeStateless(cfg, prefix, summaryLimit)
        val replacement = listOf(compactedMemoryMessage(summary)) + recent
        val replacementSize = estimate(replacement)
        check(replacementSize <= budget.inputLimit && replacementSize < estimated) {
            "A memória compactada ainda excede o limite ou não reduz o contexto."
        }
        replacement
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (!force && estimated > budget.inputLimit) throw e
        logBuffer.warn("Agent", "Compactação falhou; contexto original preservado.")
        return false
    }
    // Persist the unmodified original before replacing the active context.
    state.archive(conversation)
    // Commit the new context only after the next model call succeeds.
    conversation.clear()
    conversation.addAll(next)
    logBuffer.info("Agent", "Contexto compactado; aguardando confirmação da próxima chamada.")
    return true
}
