package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.Request
import java.io.IOException

internal suspend fun AgentOrchestratorEngine.executeStreamAttempt(
    request: Request,
    accumulator: StreamAccumulator,
    attempt: Int,
    maxRetries: Int,
): StreamAttemptResult {
    val call = httpClient.newCall(request)
    activeCallRef.set(call)
    return try {
        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                handleStreamHttpFailure(resp, attempt, maxRetries)
            } else {
                handleStreamResponse(resp, accumulator)
            }
        }
    } catch (ioe: IOException) {
        accumulator.finishPublicActivity(interrupted = true)
        if (cancelledFlag.get() || !currentCoroutineContext().isActive) {
            throw CancellationException("Execução cancelada", ioe)
        }
        if (attempt < maxRetries && accumulator.turnText.isEmpty() &&
            accumulator.turnThinking.isEmpty() && accumulator.turnWorkNotes.isEmpty() &&
            accumulator.activeBlocks.isEmpty() && accumulator.toolCalls.isEmpty() &&
            accumulator.steps.size == accumulator.initialStepCount) {
            val retryError = ioe.message
            delay(600L * (attempt + 1))
            StreamAttemptResult.Retry(retryError)
        } else {
            StreamAttemptResult.Completed(
                StreamTurnOutcome(
                    turnText = "",
                    turnThinking = "",
                    toolCalls = emptyList(),
                    stopReason = "error",
                    errorMessage = ioe.message ?: "Falha de comunicação com o servidor local.",
                ),
            )
        }
    } finally {
        activeCallRef.compareAndSet(call, null)
    }
}
