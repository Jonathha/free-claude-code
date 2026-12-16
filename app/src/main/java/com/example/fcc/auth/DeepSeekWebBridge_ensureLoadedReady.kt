package com.example.fcc.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val COMPOSER_STATE_JS = """(function() {
    if (!document.body || document.body.childElementCount === 0) return 'blank';
    var fields = document.querySelectorAll('textarea');
    for (var i = 0; i < fields.length; i++) {
        var field = fields[i], rect = field.getBoundingClientRect();
        var style = getComputedStyle(field);
        if (field.isConnected && !field.disabled && !field.readOnly &&
            rect.width > 0 && rect.height > 0 && style.display !== 'none' &&
            style.visibility !== 'hidden') return 'ready';
    }
    return fields.length ? 'composer-hidden' : 'composer-absent';
})()"""

internal suspend fun DeepSeekWebBridge.ensureLoadedReady(): Boolean {
        if (pageLoginRequired) return false
        val existingDeferred = withContext(Dispatchers.Main) {
            val wv = ensureWebViewOnMain()
            attachToHostIfAvailable(wv)
            val curUrl = wv.url.orEmpty()
            val curDef = pageReadyDeferred
            val readyOk = isDeepSeekWebOrigin(curUrl) &&
                !curUrl.contains("sign_in") &&
                !curUrl.contains("login") &&
                curDef?.isCompleted == true &&
                pageReadyOk
            if (readyOk) {
                null
            } else if (curDef != null && !curDef.isCompleted && isDeepSeekWebOrigin(curUrl)) {
                curDef
            } else {
                pageReadyOk = false
                CompletableDeferred<Boolean>().also {
                    pageReadyDeferred = it
                    wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                }
            }
        }
        val ok = existingDeferred == null ||
            withTimeoutOrNull(20_000L) { existingDeferred.await() } == true
        if (!ok) {
            pageReadyOk = false
            if (existingDeferred != null && pageReadyDeferred === existingDeferred && !existingDeferred.isCompleted) {
                existingDeferred.complete(false)
                pageReadyDeferred = null
            }
            return false
        }
        var lastState = "unavailable"
        val composerReady = withTimeoutOrNull(12_000L) {
            while (pageReadyOk && !pageLoginRequired) {
                lastState = withContext(Dispatchers.Main) {
                    val view = bgWebView
                    val currentUrl = view?.url
                    if (view == null || !isDeepSeekWebOrigin(currentUrl)) return@withContext "navigation"
                    suspendCancellableCoroutine { continuation ->
                        view.evaluateJavascript(COMPOSER_STATE_JS) { value ->
                            if (continuation.isActive) {
                                val state = if (bgWebView === view && view.url == currentUrl && pageReadyOk)
                                    value?.trim('"') ?: "unavailable" else "navigation"
                                continuation.resume(state)
                            }
                        }
                    }
                }
                if (lastState == "ready") return@withTimeoutOrNull true
                if (lastState == "navigation") return@withTimeoutOrNull false
                delay(250)
            }
            false
        } == true
        if (!composerReady) {
            pageReadyOk = false
            com.example.fcc.diagnostics.DiagnosticLog.record(
                "WARN", "DeepSeek-Web", "Interface indisponível após carregamento | estado=$lastState"
            )
            logBuffer.warn("DeepSeek-Web", "A página carregou sem campo de mensagem utilizável (estado=$lastState).")
        }
        return composerReady
    }
