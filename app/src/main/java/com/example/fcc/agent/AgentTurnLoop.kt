package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal suspend fun AgentOrchestratorEngine.runAgentTurn(
    initialMessages: List<JsonObject>,
    onProgress: (AgentProgressSnapshot) -> Unit,
    store: AgentTranscriptStore? = null,
    previousAnchor: String? = null,
    anchor: String? = null,
    fallbackInitialMessages: (() -> List<JsonObject>)? = null,
    previousPrefix: String? = null,
    currentPrefix: String? = null,
    conversationScopeOverride: String? = null,
): AgentProgressSnapshot = withContext(Dispatchers.IO) {
    runMutex.withLock {
    cancelledFlag.set(false)
    val state = AgentRunState(
        onProgress,
        saveTranscript = { messages, covered -> if (store != null && anchor != null) store.save(anchor, messages, covered, currentPrefix) },
        saveArchive = { messages -> if (store != null && anchor != null) store.archive(anchor, messages) },
        saveActivity = { detail -> if (store != null && anchor != null) store.saveActivity(anchor, detail) else null },
        saveCompletedTranscript = { messages, covered ->
            if (store != null && anchor != null) store.saveCompleted(anchor, messages, covered, currentPrefix)
        },
    )
    try {
        val saved = store?.load(previousAnchor, previousPrefix)
        val initial = if (saved != null && initialMessages.isNotEmpty()) saved + initialMessages.last() else fallbackInitialMessages?.invoke() ?: initialMessages
        state.literalUserRequest = initial.lastOrNull {
            (it["role"] as? JsonPrimitive)?.contentOrNull == "user" && !isToolResultMessage(it)
        }
        state.checkpoint(initial)
        runTurnSequence(initial, state, conversationScopeOverride)
    } catch (ce: CancellationException) {
        emitTurnCancelled(state)
    } catch (err: Exception) {
        com.example.fcc.diagnostics.DiagnosticLog.exception("Agent", err)
        emitTurnError(err, state)
    } finally {
        activeCallRef.set(null)
    }
}
}
