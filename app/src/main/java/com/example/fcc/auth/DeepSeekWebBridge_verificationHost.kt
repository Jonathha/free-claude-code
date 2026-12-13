package com.example.fcc.auth

import android.view.ViewGroup
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// A location is enough for manual inspection only. Opening it never confirms or sends a turn.
internal suspend fun DeepSeekWebBridge.openRecoveryChat(scope: String, modelId: String): DeepSeekChatLocation? {
    if (!requestMutex.tryLock()) return null
    try {
        val token = configStore.current().deepseekWebToken.takeIf { it.isNotBlank() } ?: return null
        val account = DeepSeekWebFingerprint.sha256Hex(token)
        val location = withContext(Dispatchers.IO) {
            runCatching {
                deepSeekChatLocation(account, chatSessions.latest(scope, modelId, account),
                    messageLinks.observed(scope, modelId, account))
            }.getOrNull()
        } ?: return null
        if (configStore.current().deepseekWebToken != token || !openDeepSeekChat(location.chatId)) return null
        return location
    } finally {
        requestMutex.unlock()
    }
}

internal fun DeepSeekWebBridge.attachVerificationHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
    expected: DeepSeekChatLocation? = null,
): Boolean = attachVisibleHost(host, onUnavailable) {
    val view = bgWebView ?: return@attachVisibleHost null
    val token = configStore.current().deepseekWebToken
    if (expected != null && (expected.accountKey != DeepSeekWebFingerprint.sha256Hex(token) ||
            expected.chatId != deepSeekChatIdFromUrl(view.url))) return@attachVisibleHost null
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
