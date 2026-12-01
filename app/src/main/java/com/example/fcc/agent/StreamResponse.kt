package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import okhttp3.Response

internal suspend fun AgentOrchestratorEngine.handleStreamResponse(
    resp: Response,
    accumulator: StreamAccumulator,
): StreamAttemptResult {
    val source = resp.body?.source()
        ?: return StreamAttemptResult.Completed(
            StreamTurnOutcome("", "", emptyList(), "error", "Resposta vazia do servidor local."),
        )

    while (currentCoroutineContext().isActive && !cancelledFlag.get() && !source.exhausted()) {
        val line = source.readUtf8Line() ?: break
        if (!line.startsWith("data:")) continue
        val rawData = line.removePrefix("data:").trim()
        if (rawData.isBlank() || rawData == "[DONE]") continue
        val evt = runCatching { WireTranslators.parseObject(rawData) }.getOrNull() ?: continue
        accumulator.handle(evt)
        if (accumulator.errorMessage != null) {
            return StreamAttemptResult.Completed(accumulator.toOutcome())
        }
    }

    accumulator.flushUnfinished()
    accumulator.emitProgress(AgentPhase.STREAMING_FINAL, AgentPhase.STREAMING_FINAL.defaultLabel)
    return StreamAttemptResult.Completed(accumulator.toOutcome())
}
