package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.coroutines.delay

internal suspend fun ProviderHttpClient.handleFailedOutcome(
    outcome: AttemptResult,
    target: ModelTarget,
    keyIdx: Int,
    attempt: Int,
    maxAttempts: Int,
    failure: DispatchFailure,
): Boolean {
    if (outcome is AttemptResult.HttpError) {
        failure.recordContextRejection(target.fullRef, outcome.message)
        failure.status = outcome.code
        failure.message = outcome.message
        logBuffer.warn(
            "Proxy",
            "${target.fullRef} (key #${keyIdx + 1}, attempt $attempt/$maxAttempts) " +
                "HTTP ${outcome.code}: ${outcome.message}"
        )
        val retryable = outcome.code == 429 || outcome.code >= 500 || outcome.code == 408
        if (retryable && attempt < maxAttempts) {
            delay((400L * attempt).coerceAtMost(3000L))
            return true
        }
        return false
    }
    if (outcome is AttemptResult.NetworkError) {
        failure.status = 502
        failure.message = outcome.message
        logBuffer.warn(
            "Proxy",
            "${target.fullRef} network error (attempt $attempt/$maxAttempts): ${outcome.message}"
        )
        if (attempt < maxAttempts) {
            delay((350L * attempt).coerceAtMost(2500L))
        }
    }
    return true
}
