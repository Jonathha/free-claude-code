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
                if (chatId != null && (pending.expectedChatId == null || pending.expectedChatId == chatId)) {
                    val saved = chatSessions.put(
                        pending.key,
                        DeepSeekWebChatSessions.Entry(
                            chatId, pending.modelId, pending.accountKey, pending.investigationSeen, pending.customizationApplied,
                            pending.effortGuideSeen, pending.instructionHashes,
                        ),
                    )
                    if (!saved) logBuffer.warn("DeepSeek-Web", "Falha ao persistir a associação do chat.")
                    pending.localRun?.let { run ->
                        run.confirmedRequestKey = pending.key
                        run.confirmedSystemKey = pending.systemKey
                        run.confirmedChatId = chatId
                        run.unconfirmedSubmission = false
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
                }
            }
        }
    } finally {
        cleanupRequest(reqId)
    }
}
