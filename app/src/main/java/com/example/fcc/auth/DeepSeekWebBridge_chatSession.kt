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
        if (isDeepSeekWebOrigin(wv.url.orEmpty()) && deepSeekChatIdFromUrl(wv.url) == chatId && pageReadyOk) {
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
    return withContext(Dispatchers.Main) { bgWebView?.url?.takeIf(::isDeepSeekWebOrigin)?.let(::deepSeekChatIdFromUrl) == chatId }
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
                    var id = bgWebView?.url?.takeIf(::isDeepSeekWebOrigin)?.let(::deepSeekChatIdFromUrl)
                    repeat(12) {
                        if (id != null && (pending.expectedChatId == null || pending.expectedChatId == id)) return@withContext id
                        delay(75)
                        id = bgWebView?.url?.takeIf(::isDeepSeekWebOrigin)?.let(::deepSeekChatIdFromUrl)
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
                    else {
                        clearObservedDeepSeekSubmission(pending)
                        com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
                            "Continuidade confirmada e persistida | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:finishDeepSeekTurn")
                    }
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
                    persistObservedDeepSeekChat(reqId, pending)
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
    val run = pending?.localRun ?: return
    val promptHash = pending.promptHash ?: return
    if (run.isEdit || !run.unconfirmedSubmission ||
        !synchronized(activeStreams) { reqId in submittedRequests } ||
        DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) != pending.accountKey) return
    val chatId = pending.expectedChatId ?: withContext(NonCancellable + Dispatchers.Main) {
        // The official page may publish the newly created chat URL shortly after an error.
        repeat(12) {
            val id = bgWebView?.url?.takeIf(::isDeepSeekWebOrigin)?.let(::deepSeekChatIdFromUrl)
            if (id != null) return@withContext id
            if (it < 11) delay(75)
        }
        null
    }
    if (chatId == null || !chatId.matches(Regex("[A-Za-z0-9_-]{1,128}")) ||
        DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) != pending.accountKey) return
    val scope = pending.scope
    val system = pending.systemKey
    val link = pending.messageLink
    val observedSaved = if (scope != null && system != null) {
        messageLinks.saveObserved(scope, pending.modelId, pending.accountKey,
            DeepSeekObservedSubmission(pending.key, system, chatId, promptHash, link?.fullPrompt == true))
    } else true
    val linkSaved = if (link != null) {
        messageLinks.save(run, DeepSeekWebMessageLink(
            chatId, pending.modelId, pending.accountKey, link.promptHash ?: promptHash,
            DeepSeekWebFingerprint.sha256Hex(run.userText), link.fullPrompt, link.freshCount,
        ))
    } else true
    val saved = observedSaved && linkSaved
    if (saved) com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
        "Endereço do chat preservado sem confirmar a resposta | requisição=$reqId | DeepSeekWebBridge_chatSession.kt:persistObservedDeepSeekChat")
    else logBuffer.warn("DeepSeek-Web", "Falha ao persistir o endereço do chat interrompido.")
}

internal fun DeepSeekWebBridge.clearObservedDeepSeekSubmission(pending: DeepSeekWebPendingTurn?) {
    val scope = pending?.scope ?: return
    runCatching {
        messageLinks.clearObserved(scope, pending.modelId, pending.accountKey, pending.key)
    }.onFailure {
        logBuffer.warn("DeepSeek-Web", "Não foi possível atualizar o registro do envio confirmado.")
    }
}
