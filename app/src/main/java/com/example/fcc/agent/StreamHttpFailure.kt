package com.example.fcc.agent

import kotlinx.coroutines.delay
import okhttp3.Response

internal suspend fun AgentOrchestratorEngine.handleStreamHttpFailure(
    resp: Response,
    attempt: Int,
    maxRetries: Int,
): StreamAttemptResult {
    val errBody = resp.peekBody(64 * 1024L).string()
    val parsedErr = parseProviderError(errBody)
    if ((resp.code == 429 || resp.code == 503) && attempt < maxRetries) {
        val retryError = parsedErr ?: "HTTP ${resp.code}"
        delay(700L * (attempt + 1))
        return StreamAttemptResult.Retry(retryError)
    }
    val readable = parsedErr?.takeIf { it.isNotBlank() }
        ?: "Não foi possível obter resposta (HTTP ${resp.code}). Verifique o provedor conectado."
    return StreamAttemptResult.Completed(StreamTurnOutcome("", "", emptyList(), "error", readable))
}
