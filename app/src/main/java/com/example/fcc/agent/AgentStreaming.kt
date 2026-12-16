package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.streamSingleModelCall(
    cfg: com.example.fcc.model.FccConfig,
    payload: JsonObject,
    visibleText: StringBuilder,
    thinkingText: StringBuilder,
    steps: MutableList<AgentStepRecord>,
    publicActivityCarry: DeepSeekPublicActivityCarry? = null,
    pendingPublicFoci: List<String> = emptyList(),
    emitProgress: (AgentPhase, String) -> Unit,
): StreamTurnOutcome {
    val url = endpointUrlProvider()
    val request = buildStreamRequest(url, cfg, payload)
    var lastError: String? = null
    val maxRetries = 2

    for (attempt in 0..maxRetries) {
        if (!currentCoroutineContext().isActive || cancelledFlag.get()) {
            throw CancellationException("Execução cancelada")
        }
        val accumulator = StreamAccumulator(toolExecutor, visibleText, thinkingText, steps, emitProgress, publicActivityCarry, pendingPublicFoci)
        when (val result = executeStreamAttempt(request, accumulator, attempt, maxRetries)) {
            is StreamAttemptResult.Completed -> return result.outcome
            is StreamAttemptResult.Retry -> lastError = result.error
        }
    }

    return StreamTurnOutcome(
        turnText = "",
        turnThinking = "",
        toolCalls = emptyList(),
        stopReason = "error",
        errorMessage = lastError ?: "Tempo limite ou limite de requisições atingido.",
    )
}
