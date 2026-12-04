package com.example.fcc.auth

import android.view.ViewGroup
import java.lang.ref.WeakReference
import kotlinx.coroutines.CompletableDeferred

internal fun DeepSeekWebBridge.attachHostContainerImpl(host: ViewGroup) {
        hostContainerRef = WeakReference(host)
        val wv = bgWebView ?: return
        attachToHostIfAvailable(wv)
    }

internal fun DeepSeekWebBridge.detachHostContainerImpl(host: ViewGroup) {
        if (hostContainerRef?.get() === host) {
            hostContainerRef = null
        }
        val wv = bgWebView ?: return
        if (wv.parent === host) {
            runCatching { host.removeView(wv) }
        }
    }

internal fun DeepSeekWebBridge.warmUpImpl() {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching {
                val wv = ensureWebViewOnMain()
                if (requestMutex.isLocked || pageReadyDeferred?.isCompleted == false) return@runCatching
                if (pageReadyOk && wv.url.orEmpty().startsWith(WebAccountAuthManager.DEEPSEEK_WEB_URL)) {
                    return@runCatching
                }
                authReloadedOnce = false
                pageReadyOk = false
                pageReadyDeferred = CompletableDeferred()
                wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
            }
        }
    }
