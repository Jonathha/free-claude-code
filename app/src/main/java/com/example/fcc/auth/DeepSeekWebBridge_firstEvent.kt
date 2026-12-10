package com.example.fcc.auth

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.ProxyDispatchResult
import kotlinx.coroutines.channels.Channel

internal suspend fun DeepSeekWebBridge.handleDeepSeekFirstEvent(
    reqId: String,
    channel: Channel<DeepSeekStreamEvent>,
    firstEvent: DeepSeekStreamEvent?,
    clientFormat: ClientWireFormat,
    target: ModelTarget,
    requestedModel: String,
    stream: Boolean,
    terminal: DeepSeekWebTerminal?,
    localRun: DeepSeekWebLocalRun? = null,
): AttemptResult = when (firstEvent) {
    null -> {
        val submitted = synchronized(activeStreams) { reqId in submittedRequests }
        persistObservedDeepSeekChat(reqId, pendingTurn)
        cleanupRequest(reqId)
        AttemptResult.NetworkError(
            if (submitted) "DeepSeek Web: envio iniciado, mas nenhuma resposta compatível foi confirmada."
            else "Tempo esgotado aguardando início da resposta do DeepSeek Web."
        )
    }
    is DeepSeekStreamEvent.Error -> {
        if (!firstEvent.isAuthError && localRun?.isEdit == false &&
            com.example.fcc.agent.isContextLimitError(firstEvent.message)) {
            localRun.unconfirmedSubmission = false
            clearObservedDeepSeekSubmission(pendingTurn)
            if (pendingTurn?.messageLink?.run === localRun) localRun.firstRequestStarted = false
        }
        persistObservedDeepSeekChat(reqId, pendingTurn)
        cleanupRequest(reqId)
        val code = deepSeekErrorHttpStatus(firstEvent)
        AttemptResult.HttpError(code, firstEvent.message)
    }
    is DeepSeekStreamEvent.Done -> {
        persistObservedDeepSeekChat(reqId, pendingTurn)
        cleanupRequest(reqId)
        AttemptResult.HttpError(502, "DeepSeek Web encerrou sem resposta.")
    }
    is DeepSeekStreamEvent.Open, is DeepSeekStreamEvent.Line -> {
        if (!stream) {
            collectNonStreaming(reqId, channel, firstEvent, clientFormat, target, requestedModel)
        } else {
            AttemptResult.Success(
                ProxyDispatchResult.SseSuccess(target.providerId, target.modelId) { emitLine ->
                    try {
                        streamToClient(reqId, channel, firstEvent, clientFormat, requestedModel, terminal, localRun, emitLine)
                    } finally {
                        finishDeepSeekTurn(reqId)
                    }
                }
            )
        }
    }
}
