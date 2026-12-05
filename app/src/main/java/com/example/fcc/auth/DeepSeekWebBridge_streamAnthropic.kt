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
    val nativeEdit = pendingTurn?.messageLink?.run?.takeIf { it.isEdit }
    relay.requireResponseContent = nativeEdit != null
    relay.onFinishedNormally = {
        turnCompleted = true
        if (nativeEdit != null) nativeEdit.remoteEditConfirmed = true
    }
    relay.start()
    if (firstEvent is DeepSeekStreamEvent.Line && !relay.onSseLine(firstEvent.line)) {
        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
        return
    }
    while (true) {
        val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() }
        if (ev == null) {
            emitAnthropicErrorEvent("Resposta do DeepSeek Web interrompida antes da conclusão.", emitLine)
            return
        }
        when (ev) {
            is DeepSeekStreamEvent.Line -> {
                if (!relay.onSseLine(ev.line)) {
                    val err = relay.streamErrorMessage
                    if (err != null) {
                        emitAnthropicErrorEvent(err, emitLine)
                        return
                    }
                    break
                }
            }
            is DeepSeekStreamEvent.Done -> {
                // A WebView encerrou o fluxo HTTP normalmente; este também é um fim válido.
                relay.finish(allowTerminalCall = true)
                relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                return
            }
            is DeepSeekStreamEvent.Error -> {
                logBuffer.warn("DeepSeek-Web", ev.message)
                emitAnthropicErrorEvent(ev.message, emitLine)
                return
            }
            is DeepSeekStreamEvent.Open -> Unit
        }
    }
    relay.finish()
    return

}
