package com.example.fcc.proxy

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.DeepSeekWebSearch

internal class DeepSeekWebSseRelay(
    requestedModel: String,
    terminal: DeepSeekWebTerminal? = null,
    emitLine: suspend (String) -> Unit,
) {
    private val state = DeepSeekWebSseRelayState(requestedModel, terminal, emitLine)

    internal var requireResponseContent: Boolean
        get() = state.requireResponseContent
        set(value) { state.requireResponseContent = value }

    internal var hideNativeThinking: Boolean
        get() = state.hideNativeThinking
        set(value) { state.hideNativeThinking = value }

    internal var deferSegmentFinish: Boolean
        get() = state.deferSegmentFinish
        set(value) { state.deferSegmentFinish = value }

    internal val segment: DeepSeekWebSegment get() = state.segment

    internal val hasPendingToolFrame: Boolean get() = state.terminalScanner?.hasFrameState == true

    val streamErrorMessage: String? get() = state.streamErrorMessage
    val collectedText: StringBuilder get() = state.collectedText
    val collectedThinking: StringBuilder get() = state.collectedThinking

    /** Dados de busca independentes; não são enviados como deltas de texto. */
    internal fun searchMetadata(): DeepSeekWebSearch.Snapshot = state.webSearch.snapshot()

    /** Chamado uma vez quando o DeepSeek sinaliza o fim normal da resposta (FINISHED, [DONE] ou stop). */
    var onFinishedNormally: (() -> Unit)?
        get() = state.onFinishedNormally
        set(value) { state.onFinishedNormally = value }

    internal suspend fun confirmRemoteCompletion(remoteText: String): Boolean {
        if (!state.deferSegmentFinish || state.finished || state.streamErrorMessage != null ||
            state.segment.end == DeepSeekSegmentEnd.LENGTH ||
            state.segment.end == DeepSeekSegmentEnd.OTHER) return false
        val suffix = state.segment.confirmedSuffix(remoteText) ?: return false
        if (state.segment.resumed && !state.segment.hasNewText && suffix.isEmpty()) return false
        if (suffix.isNotEmpty()) state.emitText(suffix, DeepSeekSegmentTextMode.APPEND)
        if (state.streamErrorMessage != null) return false
        state.segment.hasPendingFragment = false
        state.segment.signal(DeepSeekSegmentEnd.WEB_FINISHED)
        return true
    }

    suspend fun start() = state.start()
    suspend fun onSseLine(rawLine: String): Boolean = state.onSseLine(rawLine)
    suspend fun finish(allowTerminalCall: Boolean = false, lengthReached: Boolean = false) =
        state.finish(allowTerminalCall, lengthReached)
}
