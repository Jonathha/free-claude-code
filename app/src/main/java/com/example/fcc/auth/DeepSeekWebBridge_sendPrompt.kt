package com.example.fcc.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

internal suspend fun DeepSeekWebBridge.sendDeepSeekPrompt(
    reqId: String,
    promptText: String,
    thinking: Boolean,
    token: String,
    continueChatId: String? = null,
) {
    val reqIdJs = JsonPrimitive(reqId).toString()
    val promptJs = JsonPrimitive(promptText).toString()
    val tokenJs = JsonPrimitive(token).toString()
    val chatIdJs = if (continueChatId == null) "null" else JsonPrimitive(continueChatId).toString()
            withContext(Dispatchers.Main) {
                val wv = ensureWebViewOnMain()
                wv.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                wv.evaluateJavascript(
                    "(function(){if(typeof window.__fccSendPrompt!=='function')return 'missing';window.__fccSendPrompt($reqIdJs, $promptJs, $thinking, $tokenJs, $chatIdJs);return 'queued';})()",
                ) { result ->
                    if (result != "\"queued\"") {
                        activeStreams[reqId]?.trySend(
                            DeepSeekStreamEvent.Error("O controlador da interface do DeepSeek não foi inicializado no WebView.")
                        )
                    }
                }
            }
}
