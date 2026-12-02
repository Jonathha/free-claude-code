package com.example.fcc.auth

import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun DeepSeekWebBridge.ensureLoadedReady(): Boolean {
        val existingDeferred = withContext(Dispatchers.Main) {
            val wv = ensureWebViewOnMain()
            attachToHostIfAvailable(wv)
            val curUrl = wv.url.orEmpty()
            val curDef = pageReadyDeferred
            val readyOk = curUrl.contains("chat.deepseek.com") &&
                !curUrl.contains("sign_in") &&
                !curUrl.contains("login") &&
                curDef?.isCompleted == true &&
                pageReadyOk
            if (readyOk) {
                null
            } else if (curDef != null && !curDef.isCompleted && curUrl.contains("chat.deepseek.com")) {
                curDef
            } else {
                authReloadedOnce = false
                pageReadyOk = false
                CompletableDeferred<Boolean>().also {
                    pageReadyDeferred = it
                    wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                }
            }
        }
        if (existingDeferred == null) return true
        val ok = withTimeoutOrNull(20_000L) { existingDeferred.await() } == true
        if (!ok) {
            pageReadyOk = false
            if (pageReadyDeferred === existingDeferred && !existingDeferred.isCompleted) {
                existingDeferred.complete(false)
                pageReadyDeferred = null
            }
        }
        return ok
    }
