package com.example.fcc.agent

internal sealed interface StreamAttemptResult {
    data class Completed(val outcome: StreamTurnOutcome) : StreamAttemptResult
    data class Retry(val error: String?) : StreamAttemptResult
}
