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
                if (requestMutex.isLocked && visibleHost == null) return@runCatching
                pageLoginRequired = false
                pageReadyOk = false
                val wv = ensureWebViewOnMain()
                pageReadyDeferred?.complete(false)
                pageReadyDeferred = CompletableDeferred()
                val url = wv.url
                if (url != null && isDeepSeekWebOrigin(url) && !url.contains("sign_in") && !url.contains("/login")) {
                    handleDeepSeekPageFinished(wv, url)
                } else {
                    wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                }
            }
        }
    }
