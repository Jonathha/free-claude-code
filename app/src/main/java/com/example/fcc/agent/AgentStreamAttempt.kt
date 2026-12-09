package com.example.fcc.agent

import com.example.fcc.proxy.AGENT_CONTEXT_ROUTE_HEADER
import com.example.fcc.proxy.AGENT_ROUTE_HEADER
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
        currentCoroutineContext().ensureActive()
        if (cancelledFlag.get()) throw CancellationException("Execução cancelada")
        call.execute().use { resp ->
            val result = if (!resp.isSuccessful) {
                handleStreamHttpFailure(resp, attempt, maxRetries)
            } else {
                handleStreamResponse(resp, accumulator)
            }
            if (result is StreamAttemptResult.Completed && result.outcome.errorMessage != null) {
                fun routeHeader(name: String) = resp.header(name)?.let {
                    runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull()
                }
                val targetRef = routeHeader(AGENT_ROUTE_HEADER)
                val error = result.outcome.errorMessage
                val authProvider = if (resp.code == 401) when (targetRef?.substringBefore('/')) {
                    "openai" -> "ChatGPT"
                    "deepseek_web" -> "DeepSeek Web"
                    else -> null
                } else null
                StreamAttemptResult.Completed(result.outcome.copy(
                    targetRef = targetRef,
                    contextLimitTargetRef = routeHeader(AGENT_CONTEXT_ROUTE_HEADER),
                    errorMessage = if (authProvider != null) "Sessão $authProvider exige autenticação. $error" else error,
                ))
            } else result
        }
    } catch (ioe: IOException) {
        accumulator.finishPublicActivity(interrupted = true)
        if (cancelledFlag.get() || !currentCoroutineContext().isActive) {
            throw CancellationException("Execução cancelada", ioe)
        }
        com.example.fcc.diagnostics.DiagnosticLog.exception("Agent-Stream", ioe)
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
