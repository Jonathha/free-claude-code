package com.example.fcc.auth

import android.view.ViewGroup
import android.webkit.WebView

internal fun DeepSeekWebBridge.attachVerificationHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
): Boolean = attachVisibleHost(host, onUnavailable) {
    val view = bgWebView ?: return@attachVisibleHost null
    val token = configStore.current().deepseekWebToken
    val ownsPage = pendingTurn?.accountKey?.let { it == DeepSeekWebFingerprint.sha256Hex(token) } != false
    view.takeIf { token.isNotBlank() && ownsPage && isDeepSeekWebOrigin(it.url) }
}

internal fun DeepSeekWebBridge.attachLoginHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
): Boolean = attachVisibleHost(host, onUnavailable) { ensureWebViewOnMain() }

internal fun DeepSeekWebBridge.attachInspectorHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
): Boolean {
    if (!attachVisibleHost(host, onUnavailable) { ensureWebViewOnMain() }) return false
    bgWebView?.let { view ->
        if (view.url.isNullOrBlank() && !isDeepSeekWebOrigin(view.originalUrl)) {
            view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
        }
    }
    return true
}

internal fun DeepSeekWebBridge.reloadInspectorHost(host: ViewGroup): Boolean {
    if (visibleHost !== host) return false
    val view = ensureWebViewOnMain()
    if (view.parent !== host) return false
    if (isDeepSeekWebOrigin(view.url)) view.reload()
    else view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
    return true
}

// The visible screen owns the request mutex while it can interact with the page.
private fun DeepSeekWebBridge.attachVisibleHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
    findView: () -> WebView?,
): Boolean {
    if (visibleHost != null || !requestMutex.tryLock(host)) return false
    var attached = false
    try {
        val view = findView() ?: return false
        visibleHost = host
        visibleHostUnavailable = onUnavailable
        attachToHostIfAvailable(view)
        attached = view.parent === host
        return attached
    } finally {
        if (!attached) {
            if (visibleHost === host) {
                detachVisibleHost(host)
            } else {
                requestMutex.unlock(host)
            }
        }
    }
}

internal fun DeepSeekWebBridge.detachVisibleHost(host: ViewGroup) {
    if (visibleHost !== host) return
    visibleHost = null
    visibleHostUnavailable = null
    try {
        val view = bgWebView
        if (view?.parent === host) host.removeView(view)
        if (view != null) attachToHostIfAvailable(view)
    } finally {
        if (requestMutex.holdsLock(host)) requestMutex.unlock(host)
    }
}
