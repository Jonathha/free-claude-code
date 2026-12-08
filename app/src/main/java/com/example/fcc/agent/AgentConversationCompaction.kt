package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal fun compactionSplit(messages: List<JsonObject>, literalUser: JsonObject, retain: Int): Int? {
    // Identity is intentional: two real user turns may have exactly the same text.
    var split = messages.indexOfLast { it === literalUser }
    if (split <= 0) return null
    while (split > 1) {
        var candidate = split - 1
        if (isToolResultMessage(messages[candidate])) candidate--
        if (candidate <= 0 ||
            estimateAnthropicTokens("", JsonArray(emptyList()), messages.drop(candidate)) > retain) break
        split = candidate
    }
    return split
}

internal fun compactionSummaryBudget(initial: Int, retained: Int, limit: Int): Int =
    minOf(4_096, limit - retained, initial - retained - 1).coerceAtLeast(0)

internal suspend fun AgentOrchestratorEngine.compactActiveConversation(
    cfg: FccConfig, target: ModelTarget,
    system: String, tools: JsonArray, conversation: MutableList<JsonObject>, state: AgentRunState,
    instructionBlocks: List<String>,
    force: Boolean = false,
): Boolean {
    val literalUser = state.literalUserRequest ?: return false
    val inputLimit = contextBudget(cfg, maxEstimatedContextTokens, target).inputLimit
    fun estimate(messages: List<JsonObject>) = estimateAgentContext(cfg, target, system, tools, messages, instructionBlocks)
    val estimated = estimate(conversation)
    val trigger = inputLimit - minOf(4_000, inputLimit / 12)
    if (!force && estimated <= trigger) return false

    val retain = (inputLimit / (if (force) 10 else 5)).coerceIn(2_000, 24_000)
    val split = compactionSplit(conversation, literalUser, retain) ?: return false
    val recent = conversation.drop(split)
    val prefix = withoutProjectMemoryTools(conversation.take(split))
    if (prefix.isEmpty()) return false
    val retainedCost = estimate(listOf(compactedMemoryMessage("")) + recent)
    val outputLimit = compactionSummaryBudget(estimated, retainedCost, inputLimit)
    if (outputLimit < 128) return false

    val summaryInput = minOf(inputLimit, contextBudget(cfg, maxEstimatedContextTokens).inputLimit)
    suspend fun candidate(maxOutput: Int): List<JsonObject>? {
        val summary = summarizeStateless(cfg, prefix, summaryInput, maxOutput)
        val replacement = listOf(compactedMemoryMessage(summary)) + recent
        val size = estimate(replacement)
        return replacement.takeIf { size <= inputLimit && size < estimated }
    }
    val next = try {
        val first = try { candidate(outputLimit) } catch (_: ContextSummaryTooLong) { null }
        first ?: if (outputLimit >= 256) {
            candidate(outputLimit / 2)
        } else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // A failed local estimate or summary is not a confirmed provider overflow.
        logBuffer.warn("Agent", "Compactação falhou; contexto original preservado.")
        return false
    }
    if (next == null) {
        logBuffer.warn("Agent", "A memória não coube; contexto original preservado.")
        return false
    }
    try {
        state.archive(conversation)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        logBuffer.warn("Agent", "Não foi possível arquivar o contexto; original preservado.")
        return false
    }
    conversation.clear()
    conversation.addAll(next)
    logBuffer.info("Agent", "Contexto compactado; aguardando confirmação da próxima chamada.")
    return true
}
