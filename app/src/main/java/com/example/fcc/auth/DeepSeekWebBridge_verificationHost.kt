package com.example.fcc.auth

import android.view.ViewGroup

/**
 * Give the official page to the visible UI without navigating or constructing another WebView.
 * The UI owns the request mutex until it releases this host. No messages are sent or retried here.
 */
internal fun DeepSeekWebBridge.attachVerificationHost(
    host: ViewGroup,
    onUnavailable: () -> Unit,
): Boolean {
    if (verificationHost != null || !requestMutex.tryLock(host)) return false
    var attached = false
    try {
        val view = bgWebView ?: return false
        val token = configStore.current().deepseekWebToken
        if (token.isBlank() || !isDeepSeekWebOrigin(view.url)) return false
        if (pendingTurn?.accountKey?.let { it != DeepSeekWebFingerprint.sha256Hex(token) } == true) return false
        verificationHost = host
        verificationUnavailable = onUnavailable
        attachToHostIfAvailable(view)
        attached = view.parent === host
        return attached
    } finally {
        if (!attached) {
            if (verificationHost === host) {
                detachVerificationHost(host)
            } else {
                requestMutex.unlock(host)
            }
        }
    }
}

internal fun DeepSeekWebBridge.detachVerificationHost(host: ViewGroup) {
    if (verificationHost !== host) return
    verificationHost = null
    verificationUnavailable = null
    try {
        val view = bgWebView
        if (view?.parent === host) host.removeView(view)
        if (view != null) attachToHostIfAvailable(view)
    } finally {
        if (requestMutex.holdsLock(host)) requestMutex.unlock(host)
    }
}
