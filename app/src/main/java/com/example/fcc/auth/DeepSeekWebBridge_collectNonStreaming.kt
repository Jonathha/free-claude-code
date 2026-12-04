package com.example.fcc.auth

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun DeepSeekWebBridge.collectNonStreaming(
        reqId: String,
        channel: Channel<DeepSeekStreamEvent>,
        firstEvent: DeepSeekStreamEvent,
        clientFormat: ClientWireFormat,
        target: ModelTarget,
        requestedModel: String,
    ): AttemptResult {
        return try {
            val sink = DeepSeekWebSseRelay(requestedModel) {}
            var finishedNormally = false
            sink.onFinishedNormally = {
                turnCompleted = true
                finishedNormally = true
            }
            if (firstEvent is DeepSeekStreamEvent.Line && !sink.onSseLine(firstEvent.line)) {
                sink.streamErrorMessage?.let { return AttemptResult.HttpError(502, it) }
            }
            while (true) {
                val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() } ?: break
                when (ev) {
                    is DeepSeekStreamEvent.Line -> {
                        if (!sink.onSseLine(ev.line)) {
                            sink.streamErrorMessage?.let { return AttemptResult.HttpError(502, it) }
                            break
                        }
                    }
                    is DeepSeekStreamEvent.Done -> break
                    is DeepSeekStreamEvent.Error -> {
                        val code = if (ev.isAuthError) 401 else 502
                        return AttemptResult.HttpError(code, ev.message)
                    }
                    is DeepSeekStreamEvent.Open -> Unit
                }
            }
            if (!finishedNormally) {
                return AttemptResult.HttpError(
                    502,
                    sink.streamErrorMessage ?: "Resposta do DeepSeek Web interrompida antes da conclusão.",
                )
            }
            buildDeepSeekNonStreamingSuccess(sink, clientFormat, target, requestedModel)
        } finally {
            finishDeepSeekTurn(reqId)
        }
    }
