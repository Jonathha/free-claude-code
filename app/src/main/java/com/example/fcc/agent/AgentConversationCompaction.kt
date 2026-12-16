package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal fun compactionSplit(messages: List<JsonObject>, literalUser: JsonObject, retain: Int): Int? {
    // Identity is intentional: two real user turns may have exactly the same text.
    var split = messages.indexOfLast { it === literalUser }
    val pending = messages.indexOfFirst(::containsPendingToolResult)
    if (pending in 0 until split) split = pending - 1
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
    logBuffer.info("Agent", "Compactação: estimativa=$estimated, gatilho=$trigger, motivo=${if (force) "limite do provedor" else "orçamento local"}.")

    val retain = (inputLimit / (if (force) 10 else 5)).coerceIn(2_000, 24_000)
    val split = compactionSplit(conversation, literalUser, retain)
    val prefix = split?.let { withoutProjectMemoryTools(conversation.take(it)) }.orEmpty()
    val rawRecent = conversation.drop(split ?: 0)
    val projected = projectOlderCompletedToolResults(conversation)
    fun fits(messages: List<JsonObject>): Boolean {
        val size = estimate(messages)
        return size <= inputLimit && size < estimated
    }
    val projectionOnly = if (projected !== conversation) {
        // A new generation avoids reopening the same oversized remote DeepSeek session.
        (listOf(compactedMemoryMessage(
            "Alguns resultados antigos foram abreviados. Preserve os resultados e não repita ferramentas por causa do recorte."
        )) + projected).takeIf(::fits)
    } else null

    fun budget(recent: List<JsonObject>): Int =
        compactionSummaryBudget(estimated, estimate(listOf(compactedMemoryMessage("")) + recent), inputLimit)
    val rawBudget = if (prefix.isEmpty()) 0 else budget(rawRecent)
    val recent = if (rawBudget < 128 && projected !== conversation) projected.drop(split ?: 0) else rawRecent
    val outputLimit = if (prefix.isEmpty()) 0 else if (recent === rawRecent) rawBudget else budget(recent)
    val summaryInput = minOf(inputLimit, contextBudget(cfg, maxEstimatedContextTokens).inputLimit)
    suspend fun candidate(maxOutput: Int): List<JsonObject>? {
        val summary = summarizeStateless(cfg, prefix, summaryInput, maxOutput)
        return (listOf(compactedMemoryMessage(summary)) + recent).takeIf(::fits)
    }
    val summarized = if (outputLimit < 128 || (rawBudget < 128 && projectionOnly != null)) null else try {
        val first = try { candidate(outputLimit) } catch (_: ContextSummaryTooLong) { null }
        first ?: if (outputLimit >= 256) candidate(outputLimit / 2) else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        logBuffer.warn("Agent", "Não foi possível resumir o contexto anterior.")
        null
    }
    val next = summarized ?: projectionOnly ?: return false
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
