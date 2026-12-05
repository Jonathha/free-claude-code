package com.example.fcc.auth

import android.webkit.CookieManager
import android.webkit.WebView
import java.net.URI

internal fun isDeepSeekWebOrigin(url: String?): Boolean {
    if (url == null) return false
    return runCatching {
        val uri = URI(url)
        uri.scheme == "https" && uri.host.equals("chat.deepseek.com", ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443) && uri.userInfo == null
    }.getOrDefault(false)
}

internal fun DeepSeekWebBridge.handleDeepSeekPageFinished(view: WebView?, url: String?) {
    runCatching { CookieManager.getInstance().flush() }
    if (view == null || view !== bgWebView || url != view.url || !isDeepSeekWebOrigin(url)) return
    val cur = url.orEmpty()
    if (cur.contains("sign_in") || cur.contains("/login")) {
        logBuffer.warn("DeepSeek-Web", "O site solicitou novo login; sessão anterior não será restaurada.")
        pageLoginRequired = true
        pageReadyOk = false
        pageReadyDeferred?.complete(false)
        return
    }
    if (pageLoginRequired) {
        pageReadyDeferred?.complete(false)
        return
    }
    val pending = pageReadyDeferred
    view.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
    view.evaluateJavascript(
        "(function(){try{var raw=localStorage.getItem('userToken');if(!raw)return false;return raw.charAt(0)==='{'?!!JSON.parse(raw).value:!!raw.trim();}catch(e){return false;}})()",
    ) { result ->
        if (view !== bgWebView || view.url != cur || pageReadyDeferred !== pending || pageLoginRequired) return@evaluateJavascript
        pageReadyOk = result == "true"
        if (pageReadyOk) {
            view.evaluateJavascript(DEEPSEEK_SEARCH_GUARD_JS, null)
        } else {
            logBuffer.warn("DeepSeek-Web", "A página carregou sem uma sessão local disponível.")
        }
        pending?.complete(pageReadyOk)
    }
}
