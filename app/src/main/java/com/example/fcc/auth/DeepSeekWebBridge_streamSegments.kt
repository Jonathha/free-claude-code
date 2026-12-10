package com.example.fcc.auth

import com.example.fcc.proxy.DeepSeekWebSseRelay
import com.example.fcc.proxy.DeepSeekSegmentEnd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal const val DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX = "Resposta incompleta no DeepSeek Web."
internal fun isDeepSeekTransportInterruption(message: String): Boolean {
    val text = message.lowercase(java.util.Locale.ROOT)
    if (Regex("\\bhttp\\s+[45]\\d\\d\\b").containsMatchIn(text)) return false
    return listOf("falha lendo sse", "tempo esgotado na requisição sse", "failed to fetch",
        "networkerror", "network error", "falha de rede").any { it in text }
}

private const val CONTINUE_FAILURE = "Não foi possível confirmar a conclusão da resposta."
internal val continuationHistoryClient = OkHttpClient()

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
                is DeepSeekStreamEvent.Error -> {
                    // An explicit transport failure can arrive instead of EOF. Only reuse
                    // the existing exact-message reconciliation, never resubmit a prompt.
                    if (!current.isAuthError && isDeepSeekTransportInterruption(current.message) &&
                        confirmDeepSeekCompletion(request, relay, chatId)) {
                        relay.finish(allowTerminalCall = true)
                        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                        return
                    }
                    current.message
                }
                null -> {
                    if (confirmDeepSeekCompletion(request, relay, chatId)) {
                        relay.finish(allowTerminalCall = true)
                        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                        return
                    }
                    "Resposta do DeepSeek Web interrompida antes da conclusão."
                }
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
                    val recovered = action == DeepSeekNextSegment.Incomplete &&
                        confirmDeepSeekCompletion(request, relay, chatId)
                    if (action == DeepSeekNextSegment.Complete || action == DeepSeekNextSegment.LengthReached || recovered) {
                        relay.finish(allowTerminalCall = action == DeepSeekNextSegment.Complete || recovered,
                            lengthReached = action == DeepSeekNextSegment.LengthReached)
                        relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                        return
                    }
                    CONTINUE_FAILURE
                }
            }
            if (error != null) {
                if ((event is DeepSeekStreamEvent.Error || relay.streamErrorMessage != null) &&
                    com.example.fcc.agent.isContextLimitError(error) && count == 0 &&
                    relay.collectedText.isEmpty() && !relay.segment.hasNewText && !relay.hasPendingToolFrame) {
                    request.localRun.unconfirmedSubmission = false
                    clearObservedDeepSeekSubmission(pendingTurn)
                    if (pendingTurn?.messageLink?.run === request.localRun) request.localRun.firstRequestStarted = false
                }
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

/** EOF is not completion: reconcile with the existing account's exact remote message when possible. */
private suspend fun DeepSeekWebBridge.confirmDeepSeekCompletion(
    request: DeepSeekNativeContinuation, relay: DeepSeekWebSseRelay, pinnedChatId: String?,
): Boolean {
    fun reject(reason: String): Boolean {
        com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "DeepSeek-Web",
            "Recuperação não confirmada | motivo=$reason | requisição=${request.originalReqId} | DeepSeekWebBridge_streamSegments.kt:confirmDeepSeekCompletion")
        return false
    }
    if (relay.streamErrorMessage != null ||
        relay.segment.end == DeepSeekSegmentEnd.LENGTH || relay.segment.end == DeepSeekSegmentEnd.OTHER)
        return reject("FLUXO_INCOMPLETO_OU_INVALIDO")
    val messageId = relay.segment.messageId ?: return reject("MENSAGEM_SEM_IDENTIDADE")
    val pending = pendingTurn?.takeIf { it.localRun === request.localRun && it.accountKey == request.accountKey }
        ?: return reject("REQUISICAO_DIVERGENTE")
    val promptHash = pending.promptHash ?: return reject("ENVIO_SEM_COMPROVACAO")
    if (!isNativeContinuationActive(request)) return reject("SESSAO_INATIVA")
    val chatId = withContext(Dispatchers.Main) { deepSeekChatIdFromUrl(bgWebView?.url) }
        ?: return reject("CHAT_NAO_IDENTIFICADO")
    if ((pinnedChatId != null && pinnedChatId != chatId) ||
        (pending.expectedChatId != null && pending.expectedChatId != chatId)) return reject("CHAT_DIVERGENTE")
    val token = configStore.current().deepseekWebToken
    if (DeepSeekWebFingerprint.sha256Hex(token) != request.accountKey) return reject("CONTA_ALTERADA")
    // The remote history endpoint may lag behind the SSE completion signal. Re-read
    // the same chat for a short bounded period; never submit the prompt again.
    var branch: List<DeepSeekHistoryMessage>? = null
    for (attempt in 0 until 4) {
        if (attempt > 0) delay(400)
        val current = withContext(Dispatchers.IO) { readDeepSeekHistory(continuationHistoryClient, chatId, token) }
            ?: return reject("HISTORICO_INDISPONIVEL")
        if (!isNativeContinuationActive(request) || pendingTurn !== pending ||
            withContext(Dispatchers.Main) { deepSeekChatIdFromUrl(bgWebView?.url) } != chatId)
            return reject("SESSAO_MUDOU_DURANTE_LEITURA")
        branch = current
        val last = current.lastOrNull()
        if (last?.role == "assistant" && last.id == messageId && last.finished) break
        if (last?.role == "assistant" && last.id != messageId) return reject("RESPOSTA_DIVERGENTE")
        if (last?.role == "user" && !deepSeekHistoryMatchesPrompt(last, promptHash))
            return reject("MENSAGEM_ORIGINAL_DIVERGENTE")
    }
    val confirmedBranch = branch ?: return reject("HISTORICO_INDISPONIVEL")
    val answer = confirmedBranch.lastOrNull() ?: return reject("HISTORICO_SEM_RESPOSTA")
    if (answer.role != "assistant" || answer.id != messageId)
        return reject("RESPOSTA_DIVERGENTE")
    if (!answer.finished) return reject("RESPOSTA_AINDA_EM_ANDAMENTO")
    if (!answer.textOnly) return reject("RESPOSTA_COM_CONTEUDO_NAO_TEXTUAL")
    confirmedBranch.getOrNull(confirmedBranch.size - 2)?.takeIf {
        it.role == "user" && it.id == answer.parentId && it.finished && deepSeekHistoryMatchesPrompt(it, promptHash)
    } ?: return reject("MENSAGEM_ORIGINAL_DIVERGENTE")
    if (!relay.confirmRemoteCompletion(answer.text)) return reject("CONTEUDO_RECEBIDO_DIVERGENTE")
    com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
        "Resposta recuperada do histórico confirmado | requisição=${request.originalReqId} | DeepSeekWebBridge_streamSegments.kt:confirmDeepSeekCompletion")
    logBuffer.info("DeepSeek-Web", "Conclusão confirmada no histórico da mensagem " + answer.id + ".")
    return true
}
