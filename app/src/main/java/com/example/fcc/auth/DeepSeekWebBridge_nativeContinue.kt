package com.example.fcc.auth

import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlin.coroutines.resume

internal data class DeepSeekNativeContinuation(
    val originalReqId: String,
    val accountKey: String,
    val localRun: DeepSeekWebLocalRun,
)

internal fun DeepSeekWebBridge.claimNativeContinuation(reqId: String): Boolean = synchronized(activeStreams) {
    val request = nativeContinuations[reqId] ?: return@synchronized false
    activeStreams.containsKey(reqId) && activeStreams.containsKey(request.originalReqId) &&
        isNativeContinuationActive(request) && submittedRequests.add(reqId)
}

internal fun DeepSeekWebBridge.isNativeContinuationActive(request: DeepSeekNativeContinuation): Boolean {
    val token = configStore.current().deepseekWebToken
    return token.isNotBlank() && DeepSeekWebLocalRuns.isActive(request.localRun) &&
        DeepSeekWebFingerprint.sha256Hex(token) == request.accountKey && !pageLoginRequired
}

internal fun DeepSeekWebBridge.retireNativeContinuation(reqId: String) {
    synchronized(activeStreams) {
        nativeContinuations.remove(reqId)
        submittedRequests.remove(reqId)
        activeStreams.remove(reqId)?.close()
    }
    val encodedId = JsonPrimitive(reqId).toString()
    android.os.Handler(android.os.Looper.getMainLooper()).post {
        runCatching {
            bgWebView?.evaluateJavascript(
                "if (typeof window.__fccCancelPendingSend === 'function') window.__fccCancelPendingSend($encodedId);" +
                    "if (window.__fccContinueRequestId === $encodedId) window.__fccContinueRequestId = null;",
                null,
            )
        }
    }
}

internal suspend fun DeepSeekWebBridge.tryNativeContinue(
    reqId: String, chatId: String, messageId: Long, request: DeepSeekNativeContinuation, probeOnly: Boolean,
): String = withContext(Dispatchers.Main) {
    val webView = bgWebView ?: return@withContext "inactive"
    if (!isNativeContinuationActive(request)) return@withContext "inactive"
    val call = "window.__fccNativeContinue(${JsonPrimitive(reqId)},${JsonPrimitive(chatId)}," +
        "${JsonPrimitive(messageId.toString())},$probeOnly)"
    var status = "missing"
    repeat(8) { poll ->
        if (bgWebView !== webView || !isNativeContinuationActive(request)) return@withContext "inactive"
        val script = if (poll == 0) "$DEEPSEEK_NATIVE_CONTINUE_JS\n$call" else call
        status = webView.evaluateNativeContinue(script)
        if (status != "missing" && status != "disabled" && status != "stale") return@withContext status
        if (poll != 7) delay(75)
    }
    status
}

private suspend fun WebView.evaluateNativeContinue(script: String): String = suspendCancellableCoroutine { cont ->
    try {
        evaluateJavascript(script) { value -> if (cont.isActive) cont.resume(value?.trim('"') ?: "failed") }
    } catch (_: RuntimeException) {
        if (cont.isActive) cont.resume("failed")
    }
}
