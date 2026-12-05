package com.example.fcc.auth

import android.webkit.CookieManager
import android.webkit.WebView
import kotlinx.serialization.json.JsonPrimitive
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
                    val cur = url.orEmpty()
                    if (isDeepSeekWebOrigin(cur) && isDeepSeekWebOrigin(view?.url)) {
                        view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                        if (cur.contains("sign_in") || cur.contains("login")) {
                            val token = configStore.current().deepseekWebToken
                            if (token.isNotBlank() && !authReloadedOnce && view != null) {
                                authReloadedOnce = true
                                val tokJs = JsonPrimitive(token).toString()
                                view.evaluateJavascript(
                                    "(function(){try{localStorage.setItem('userToken',JSON.stringify({value:$tokJs,__version:'0'}));return localStorage.getItem('userToken')!==null?'stored':'missing';}catch(e){return 'error:'+String(e);}})();",
                                ) { result ->
                                    if (result == "\"stored\"") {
                                        view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                                    } else {
                                        logBuffer.warn("DeepSeek-Web", "Não foi possível persistir a sessão no armazenamento do site.")
                                        pageReadyOk = false
                                        pageReadyDeferred?.complete(false)
                                    }
                                }
                                return
                            }
                            logBuffer.warn("DeepSeek-Web", "Redirecionado para login ($cur); sessão não autenticada.")
                            pageReadyOk = false
                            pageReadyDeferred?.complete(false)
                        } else {
                            view?.evaluateJavascript(DEEPSEEK_SEARCH_GUARD_JS, null)
                            pageReadyOk = true
                            pageReadyDeferred?.complete(true)
                        }
                    }
                }
