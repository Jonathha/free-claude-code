package com.example.fcc.auth

import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun DeepSeekWebBridge.streamAnthropicToClient(
    channel: Channel<DeepSeekStreamEvent>,
    firstEvent: DeepSeekStreamEvent,
    requestedModel: String,
    terminal: DeepSeekWebTerminal?,
    emitLine: suspend (String) -> Unit,
) {
    val relay = DeepSeekWebSseRelay(requestedModel, terminal, emitLine)
    relay.onFinishedNormally = { turnCompleted = true }
    relay.start()
    if (firstEvent is DeepSeekStreamEvent.Line && !relay.onSseLine(firstEvent.line)) {
        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
        return
    }
    while (true) {
        val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() }
        if (ev == null) {
            if (relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                emitAnthropicErrorEvent("Tempo esgotado recebendo stream do DeepSeek Web.", emitLine)
                return
            }
            break
        }
        when (ev) {
            is DeepSeekStreamEvent.Line -> {
                if (!relay.onSseLine(ev.line)) {
                    val err = relay.streamErrorMessage
                    if (err != null && relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                        emitAnthropicErrorEvent(err, emitLine)
                        return
                    }
                    break
                }
            }
            is DeepSeekStreamEvent.Done -> {
                relay.finish()
                return
            }
            is DeepSeekStreamEvent.Error -> {
                logBuffer.warn("DeepSeek-Web", ev.message)
                if (relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                    emitAnthropicErrorEvent(ev.message, emitLine)
                    return
                }
                relay.finish()
                return
            }
            is DeepSeekStreamEvent.Open -> Unit
        }
    }
    relay.finish()
    return

}
