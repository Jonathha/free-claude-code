package com.example.fcc.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

internal suspend fun DeepSeekWebBridge.sendDeepSeekPrompt(
    reqId: String,
    promptText: String,
    continueChatId: String?,
    deepThinkEnabled: Boolean,
) {
    val reqIdJs = JsonPrimitive(reqId).toString()
    val promptJs = JsonPrimitive(promptText).toString()
    val chatIdJs = if (continueChatId == null) "null" else JsonPrimitive(continueChatId).toString()
            withContext(Dispatchers.Main) {
                val wv = ensureWebViewOnMain()
                wv.evaluateJavascript(DEEPSEEK_SEARCH_GUARD_JS, null)
                wv.evaluateJavascript(DEEPSEEK_DEEP_THINK_JS, null)
                wv.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                wv.evaluateJavascript(
                    "(function(){if(typeof window.__fccSendPrompt!=='function')return 'missing';window.__fccSendPrompt($reqIdJs, $promptJs, $chatIdJs, $deepThinkEnabled);return 'queued';})()",
                ) { result ->
                    if (result != "\"queued\"") {
                        activeStreams[reqId]?.trySend(
                            DeepSeekStreamEvent.Error("O controlador da interface do DeepSeek não foi inicializado no WebView.")
                        )
                    }
                }
            }
}
