package com.example.fcc.auth

import android.webkit.CookieManager
import android.webkit.WebView
import kotlinx.serialization.json.JsonPrimitive

internal fun DeepSeekWebBridge.handleDeepSeekPageFinished(view: WebView?, url: String?) {
                    runCatching { CookieManager.getInstance().flush() }
                    view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                    val cur = url.orEmpty()
                    if (cur.contains("chat.deepseek.com")) {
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
