package com.example.fcc.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

internal suspend fun DeepSeekWebBridge.editDeepSeekPrompt(
    reqId: String,
    target: DeepSeekWebEditTarget,
    newText: String,
    replacement: String?,
    deepThinkEnabled: Boolean,
) = withContext(Dispatchers.Main) {
    val view = ensureWebViewOnMain()
    fun js(value: String?): String = value?.let { JsonPrimitive(it).toString() } ?: "null"
    view.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
    view.evaluateJavascript(DEEPSEEK_DEEP_THINK_JS, null)
    view.evaluateJavascript(DEEPSEEK_EDIT_HOOK_JS, null)
    val args = listOf(
        js(reqId), js(target.chatId), js(target.originalText), js(target.promptHash),
        js(newText), js(replacement), deepThinkEnabled.toString(),
    ).joinToString(",")
    view.evaluateJavascript(
        "(function(){if(typeof window.__fccEditPrompt!=='function')return 'missing';window.__fccEditPrompt($args);return 'queued';})()",
    ) { result ->
        if (result != "\"queued\"") {
            activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Error("Editor DeepSeek indisponível."))
        }
    }
}
