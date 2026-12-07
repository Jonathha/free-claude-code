package com.example.fcc.auth

import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal const val DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX = "Resposta incompleta no DeepSeek Web."
private const val CONTINUE_FAILURE = "Não foi possível confirmar a conclusão da resposta."

internal suspend fun DeepSeekWebBridge.streamLocalDeepSeekSegments(
    request: DeepSeekNativeContinuation,
    original: Channel<DeepSeekStreamEvent>,
    firstEvent: DeepSeekStreamEvent,
    relay: DeepSeekWebSseRelay,
    emitLine: suspend (String) -> Unit,
) {
    var channel = original
    var event: DeepSeekStreamEvent? = firstEvent
    var segmentId: String? = null
    var chatId: String? = null
    var count = 0
    var opened = true
    try {
        while (true) {
            val error = when (val current = event) {
                is DeepSeekStreamEvent.Open -> { opened = true; null }
                is DeepSeekStreamEvent.Line -> {
                    if (relay.onSseLine(current.line)) null
                    else relay.streamErrorMessage ?: CONTINUE_FAILURE
                }
                is DeepSeekStreamEvent.Error -> current.message
                null -> "Resposta do DeepSeek Web interrompida antes da conclusão."
                is DeepSeekStreamEvent.Done -> {
                    segmentId?.let(::retireNativeContinuation)
                    segmentId = null
                    val action = nextDeepSeekSegmentAction(request, relay, chatId, count)
                    if (action is DeepSeekNextSegment.Started) {
                        chatId = action.chatId
                        segmentId = action.reqId
                        channel = action.channel
                        relay.segment.beginContinuation()
                        opened = false
                        count++
                        event = withTimeoutOrNull(25_000L) { channel.receiveCatching().getOrNull() }
                        continue
                    }
                    if (action == DeepSeekNextSegment.Complete || action == DeepSeekNextSegment.LengthReached) {
                        relay.finish(allowTerminalCall = action == DeepSeekNextSegment.Complete,
                            lengthReached = action == DeepSeekNextSegment.LengthReached)
                        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                        return
                    }
                    CONTINUE_FAILURE
                }
            }
            if (error != null) {
                logBuffer.warn("DeepSeek-Web", error)
                val detail = if (relay.collectedText.isNotBlank()) "$DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX $error" else error
                emitAnthropicErrorEvent(detail, emitLine)
                return
            }
            event = withTimeoutOrNull(if (opened) 90_000L else 25_000L) { channel.receiveCatching().getOrNull() }
        }
    } finally {
        segmentId?.let(::retireNativeContinuation)
    }
}
