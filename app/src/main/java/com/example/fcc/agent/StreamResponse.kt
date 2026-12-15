package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.contentOrNull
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

    var receivedMessageStop = false
    while (currentCoroutineContext().isActive && !cancelledFlag.get() && !source.exhausted()) {
        val line = source.readUtf8Line() ?: break
        if (!line.startsWith("data:")) continue
        val rawData = line.removePrefix("data:").trim()
        if (rawData.isBlank() || rawData == "[DONE]") continue
        val evt = runCatching { WireTranslators.parseObject(rawData) }.getOrNull() ?: continue
        accumulator.handle(evt)
        if (accumulator.errorMessage != null) {
            accumulator.flushUnfinished()
            return StreamAttemptResult.Completed(accumulator.toOutcome())
        }
        if (evt["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "message_stop") {
            receivedMessageStop = true
        }
    }

    throwIfTurnCancelled()
    if (!receivedMessageStop) {
        accumulator.errorMessage = "Resposta do provedor interrompida antes da conclusão."
        accumulator.stopReason = "error"
    }
    accumulator.flushUnfinished()
    return StreamAttemptResult.Completed(accumulator.toOutcome())
}
