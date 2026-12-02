package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.runAgentTurn(
    initialMessages: List<JsonObject>,
    onProgress: (AgentProgressSnapshot) -> Unit,
): AgentProgressSnapshot = withContext(Dispatchers.IO) {
    cancelledFlag.set(false)
    val state = AgentRunState(onProgress)
    try {
        runTurnSequence(initialMessages, state)
    } catch (ce: CancellationException) {
        emitTurnCancelled(state)
    } catch (err: Exception) {
        emitTurnError(err, state)
    } finally {
        activeCallRef.set(null)
    }
}
