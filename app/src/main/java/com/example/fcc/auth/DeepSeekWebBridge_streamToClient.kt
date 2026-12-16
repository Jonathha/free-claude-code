package com.example.fcc.auth

import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.DeepSeekWebSseRelay
import com.example.fcc.proxy.emitAggregatedStream
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun DeepSeekWebBridge.streamToClient(
        reqId: String,
        channel: Channel<DeepSeekStreamEvent>,
        firstEvent: DeepSeekStreamEvent,
        clientFormat: ClientWireFormat,
        requestedModel: String,
        terminal: DeepSeekWebTerminal?,
        localRun: DeepSeekWebLocalRun?,
        emitLine: suspend (String) -> Unit,
    ) {
        if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES) {
            streamAnthropicToClient(reqId, channel, firstEvent, requestedModel, terminal, localRun, emitLine)
            return
        }

        val sink = DeepSeekWebSseRelay(requestedModel) {}
        var finishedNormally = false
        sink.onFinishedNormally = {
            turnCompleted = true
            finishedNormally = true
        }
        if (firstEvent is DeepSeekStreamEvent.Line) sink.onSseLine(firstEvent.line)
        while (true) {
            val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() } ?: break
            when (ev) {
                is DeepSeekStreamEvent.Line -> if (!sink.onSseLine(ev.line)) break
                is DeepSeekStreamEvent.Done -> break
                is DeepSeekStreamEvent.Error -> {
                    logBuffer.warn("DeepSeek-Web", ev.message)
                    break
                }
                is DeepSeekStreamEvent.Open -> Unit
            }
        }
        val content = sink.collectedText.toString()
        val textOut = if (finishedNormally) {
            content
        } else {
            val error = sink.streamErrorMessage ?: "Resposta do DeepSeek Web interrompida."
            if (content.isBlank()) error else "$content\n\n[Resposta incompleta: $error]"
        }
        emitAggregatedStream(clientFormat, requestedModel, textOut, emitLine)
    }
