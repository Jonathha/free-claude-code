package com.example.fcc.auth

import com.example.fcc.proxy.DeepSeekSegmentEnd
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val MAX_NATIVE_CONTINUATIONS = 2

internal sealed interface DeepSeekNextSegment {
    data object Complete : DeepSeekNextSegment
    data object Incomplete : DeepSeekNextSegment
    data object LengthReached : DeepSeekNextSegment
    data class Started(
        val chatId: String, val reqId: String, val channel: Channel<DeepSeekStreamEvent>,
    ) : DeepSeekNextSegment
}

internal suspend fun DeepSeekWebBridge.nextDeepSeekSegmentAction(
    request: DeepSeekNativeContinuation, relay: DeepSeekWebSseRelay, pinnedChatId: String?, count: Int,
): DeepSeekNextSegment {
    // A pending-fragment update can arrive after FINISHED; do not misclassify it as a full answer.
    val signalledEnd = relay.segment.end
    val end = if (relay.segment.hasPendingFragment == true &&
        (signalledEnd == null || signalledEnd == DeepSeekSegmentEnd.WEB_FINISHED)) DeepSeekSegmentEnd.LENGTH
        else signalledEnd
    if (end == DeepSeekSegmentEnd.STOP) return if (relay.segment.hasPendingFragment == true)
        DeepSeekNextSegment.Incomplete else DeepSeekNextSegment.Complete
    // EOF alone neither authorizes Continue nor proves a tool frame is complete.
    if (end == null || end == DeepSeekSegmentEnd.OTHER) return DeepSeekNextSegment.Incomplete

    val noControl = if (end == DeepSeekSegmentEnd.LENGTH) DeepSeekNextSegment.Incomplete else DeepSeekNextSegment.Complete
    val messageId = relay.segment.messageId ?: return noControl
    if (!relay.segment.hasNewText) return if (relay.segment.resumed) DeepSeekNextSegment.Incomplete else noControl
    if (!isNativeContinuationActive(request)) return DeepSeekNextSegment.Incomplete
    val actualChat = withContext(Dispatchers.Main) { deepSeekChatIdFromUrl(bgWebView?.url) }
        ?: return noControl
    if (pinnedChatId != null && pinnedChatId != actualChat) return DeepSeekNextSegment.Incomplete
    val reqId = UUID.randomUUID().toString().take(12)
    // A cutoff that caught an unfinished or complete tool frame must not execute it.
    if (count >= MAX_NATIVE_CONTINUATIONS || relay.hasPendingToolFrame) {
        val result = withTimeoutOrNull(2_000L) { tryNativeContinue(reqId, actualChat, messageId, request, probeOnly = true) }
        // The next agent turn may continue a known truncated response in the same chat.
        // Never do so when a tool frame is pending or the remote message is uncertain.
        if (count >= MAX_NATIVE_CONTINUATIONS && !relay.hasPendingToolFrame &&
            end == DeepSeekSegmentEnd.LENGTH && result == "available") {
            relay.segment.signal(DeepSeekSegmentEnd.LENGTH)
            return DeepSeekNextSegment.LengthReached
        }
        return if (result == "missing") noControl else DeepSeekNextSegment.Incomplete
    }
    val channel = Channel<DeepSeekStreamEvent>(Channel.UNLIMITED)
    nativeContinuations[reqId] = request
    activeStreams[reqId] = channel
    var continued = false
    try {
        val result = withTimeoutOrNull(2_000L) { tryNativeContinue(reqId, actualChat, messageId, request, probeOnly = false) }
        if (result == "started") {
            continued = true
            return DeepSeekNextSegment.Started(actualChat, reqId, channel)
        }
        return if (result == "missing") noControl else DeepSeekNextSegment.Incomplete
    } finally {
        if (!continued) retireNativeContinuation(reqId)
    }
}
