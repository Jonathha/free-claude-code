package com.example.fcc.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Inicia uma conversa vazia antes do envio, sem clicar em controles incertos da página. */
internal suspend fun DeepSeekWebBridge.prepareFreshDeepSeekChat(): Boolean {
    if (pageLoginRequired) return false
    val pending = withContext(Dispatchers.Main) {
        val wv = ensureWebViewOnMain()
        attachToHostIfAvailable(wv)
        if (deepSeekChatIdFromUrl(wv.url) == null && pageReadyOk) {
            null
        } else {
            pageReadyOk = false
            CompletableDeferred<Boolean>().also {
                pageReadyDeferred = it
                wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
            }
        }
    }
    if (pending == null) return true
    val loaded = withTimeoutOrNull(20_000L) { pending.await() } == true
    if (!loaded) {
        pageReadyOk = false
        if (pageReadyDeferred === pending && !pending.isCompleted) {
            pending.complete(false)
            pageReadyDeferred = null
        }
        return false
    }
    return withContext(Dispatchers.Main) {
        deepSeekChatIdFromUrl(bgWebView?.url) == null
    }
}
