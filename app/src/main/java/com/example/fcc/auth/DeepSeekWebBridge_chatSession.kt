package com.example.fcc.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Deixa o WebView em /a/chat/s/<chatId>. Devolve false se não for possível confirmar
 * que a página está nesse chat; uma continuação não confirmada não deve criar outro chat.
 */
internal suspend fun DeepSeekWebBridge.openDeepSeekChat(chatId: String): Boolean {
    if (pageLoginRequired) return false
    val pending = withContext(Dispatchers.Main) {
        val wv = ensureWebViewOnMain()
        attachToHostIfAvailable(wv)
        if (deepSeekChatIdFromUrl(wv.url) == chatId && pageReadyOk) {
            null
        } else {
            pageReadyOk = false
            CompletableDeferred<Boolean>().also {
                pageReadyDeferred = it
                wv.loadUrl(deepSeekChatUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL, chatId))
            }
        }
    }
    if (pending != null) {
        val ok = withTimeoutOrNull(20_000L) { pending.await() } == true
        if (!ok) {
            pageReadyOk = false
            if (pageReadyDeferred === pending && !pending.isCompleted) {
                pending.complete(false)
                pageReadyDeferred = null
            }
            return false
        }
    }
    return withContext(Dispatchers.Main) { deepSeekChatIdFromUrl(bgWebView?.url) == chatId }
}

/**
 * Fecha o turno: se o DeepSeek terminou a resposta normalmente, grava em qual chat a conversa
 * ficou (lido da URL do WebView). Sempre libera a requisição no final.
 */
internal suspend fun DeepSeekWebBridge.finishDeepSeekTurn(reqId: String) {
    val pending = pendingTurn
    val completed = turnCompleted
    pendingTurn = null
    turnCompleted = false
    if (pending?.messageLink?.run?.isEdit == true && !completed) pageReadyOk = false
    try {
        if (pending != null && completed) {
            runCatching {
                val chatId = withContext(NonCancellable + Dispatchers.Main) {
                    var id = deepSeekChatIdFromUrl(bgWebView?.url)
                    repeat(12) {
                        if (id != null && (pending.expectedChatId == null || pending.expectedChatId == id)) return@withContext id
                        delay(75)
                        id = deepSeekChatIdFromUrl(bgWebView?.url)
                    }
                    id
                }
                val accountMatches = DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) == pending.accountKey
                if (accountMatches && chatId != null && (pending.expectedChatId == null || pending.expectedChatId == chatId)) {
                    val entry = DeepSeekWebChatSessions.Entry(
                        chatId, pending.modelId, pending.accountKey, pending.investigationSeen, pending.customizationApplied,
                        pending.effortGuideSeen, pending.instructionHashes,
                        systemKey = pending.systemKey.takeIf { pending.scope != null },
                    )
                    val saved = chatSessions.putConfirmed(pending.scope, pending.key, entry)
                    if (!saved) logBuffer.warn("DeepSeek-Web", "Falha ao persistir a associação do chat.")
                    else com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
                        "Continuidade confirmada e persistida | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:finishDeepSeekTurn")
                    pending.localRun?.let { run ->
                        run.confirmedRequestKey = pending.key
                        run.confirmedSystemKey = pending.systemKey
                        run.confirmedChatId = chatId
                        run.confirmedModelId = pending.modelId
                        run.confirmedAccountKey = pending.accountKey
                        run.unconfirmedSubmission = false
                        run.authorizedCompactionGeneration = null
                        // The durable transcript omits ephemeral memory calls and their results.
                        // Associate its exact completed prefix with this same confirmed remote chat.
                        run.completedHistoryWriter = { messages ->
                            val scope = pending.scope
                            val system = pending.systemKey
                            if (scope != null && system != null && DeepSeekWebLocalRuns.isActive(run) &&
                                run.confirmedRequestKey == pending.key &&
                                DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) == pending.accountKey &&
                                chatSessions.latest(scope, pending.modelId, pending.accountKey)?.confirmedKey == pending.key) {
                                val turns = deepSeekWebTurns(kotlinx.serialization.json.JsonObject(mapOf(
                                    "messages" to kotlinx.serialization.json.JsonArray(messages))))
                                if (turns.lastOrNull()?.first == "assistant") {
                                    val key = DeepSeekWebFingerprint.chain(system, turns).last()
                                    if (!chatSessions.putConfirmed(scope, key, entry))
                                        logBuffer.warn("DeepSeek-Web", "Falha ao persistir o prefixo concluído.")
                                }
                            }
                        }
                    }
                    val link = pending.messageLink
                    val hash = link?.promptHash
                    if (link != null && hash != null) {
                        val stored = messageLinks.save(link.run, DeepSeekWebMessageLink(
                            chatId, pending.modelId, pending.accountKey, hash,
                            DeepSeekWebFingerprint.sha256Hex(link.run.userText),
                            link.fullPrompt, link.freshCount,
                        ))
                        if (!stored) logBuffer.warn("DeepSeek-Web", "Falha ao persistir a associação da mensagem.")
                        if (link.run.isEdit) link.run.remoteEditConfirmed = true
                    }
                } else {
                    val reason = if (!accountMatches) "CONTA_ALTERADA" else "CHAT_NAO_CONFIRMADO"
                    com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "DeepSeek-Web",
                        "Fim remoto sem associação confirmada | motivo=$reason | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:finishDeepSeekTurn")
                }
            }.onFailure { error ->
                if (error is Exception && error !is kotlinx.coroutines.CancellationException)
                    com.example.fcc.diagnostics.DiagnosticLog.exception("DeepSeek-Web", error)
            }
        } else if (pending?.localRun?.unconfirmedSubmission == true) {
            com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "DeepSeek-Web",
                "Envio anterior sem conclusão confirmada | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:finishDeepSeekTurn")
            persistObservedDeepSeekChat(reqId, pending)
        }
    } finally {
        cleanupRequest(reqId)
    }
}

/** Save only the observed chat location after a submission, never a completion receipt. */
internal suspend fun DeepSeekWebBridge.persistObservedDeepSeekChat(
    reqId: String, pending: DeepSeekWebPendingTurn?,
) {
    val link = pending?.messageLink ?: return
    val promptHash = link.promptHash ?: return
    if (link.run.isEdit || !link.run.unconfirmedSubmission ||
        !synchronized(activeStreams) { reqId in submittedRequests } ||
        DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) != pending.accountKey) return
    val chatId = withContext(NonCancellable + Dispatchers.Main) {
        bgWebView?.url?.takeIf(::isDeepSeekWebOrigin)?.let(::deepSeekChatIdFromUrl)
    }
    if (chatId == null || (pending.expectedChatId != null && pending.expectedChatId != chatId)) return
    val saved = messageLinks.save(link.run, DeepSeekWebMessageLink(
        chatId, pending.modelId, pending.accountKey, promptHash,
        DeepSeekWebFingerprint.sha256Hex(link.run.userText),
        link.fullPrompt, link.freshCount,
    ))
    if (saved) com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
        "Endereço do chat preservado sem confirmar a resposta | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:persistObservedDeepSeekChat")
    else logBuffer.warn("DeepSeek-Web", "Falha ao persistir o endereço do chat interrompido.")
}
