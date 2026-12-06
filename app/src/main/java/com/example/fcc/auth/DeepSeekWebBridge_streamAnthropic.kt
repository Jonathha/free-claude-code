package com.example.fcc.auth

import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun DeepSeekWebBridge.streamAnthropicToClient(
    reqId: String,
    channel: Channel<DeepSeekStreamEvent>,
    firstEvent: DeepSeekStreamEvent,
    requestedModel: String,
    terminal: DeepSeekWebTerminal?,
    localRun: DeepSeekWebLocalRun?,
    emitLine: suspend (String) -> Unit,
) {
    val relay = DeepSeekWebSseRelay(requestedModel, terminal, emitLine)
    val nativeEdit = pendingTurn?.messageLink?.run?.takeIf { it.isEdit }
    relay.requireResponseContent = nativeEdit != null
    relay.hideNativeThinking = localRun != null
    relay.onFinishedNormally = {
        turnCompleted = true
        if (nativeEdit != null) nativeEdit.remoteEditConfirmed = true
    }
    val pending = pendingTurn
    relay.start()
    if (localRun != null && !localRun.isEdit && pending != null) {
        relay.deferSegmentFinish = true
        streamLocalDeepSeekSegments(
            DeepSeekNativeContinuation(reqId, pending.accountKey, localRun),
            channel, firstEvent, relay, emitLine,
        )
        return
    }

    var event: DeepSeekStreamEvent? = firstEvent
    while (true) {
        when (val current = event) {
            is DeepSeekStreamEvent.Line -> if (!relay.onSseLine(current.line)) break
            is DeepSeekStreamEvent.Done -> {
                relay.finish(allowTerminalCall = true)
                break
            }
            is DeepSeekStreamEvent.Error -> {
                logBuffer.warn("DeepSeek-Web", current.message)
                emitAnthropicErrorEvent(current.message, emitLine)
                return
            }
            is DeepSeekStreamEvent.Open -> Unit
            null -> {
                emitAnthropicErrorEvent("Resposta do DeepSeek Web interrompida antes da conclusão.", emitLine)
                return
            }
        }
        event = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() }
    }
    relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
}
