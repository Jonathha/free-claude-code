package com.example.fcc.auth

import android.os.Handler
import android.os.Looper
import kotlinx.serialization.json.JsonPrimitive


internal fun DeepSeekWebBridge.cleanupRequest(reqId: String) {
        val channel = synchronized(activeStreams) {
            val submitted = submittedRequests.remove(reqId)
            activeStreams.remove(reqId)?.also {
                if (!submitted) pendingTurn?.messageLink?.run?.takeUnless { it.isEdit }?.let { run ->
                    run.firstRequestStarted = false
                }
            }
        } ?: return
        channel.close()
        val reqIdJs = JsonPrimitive(reqId).toString()
        Handler(Looper.getMainLooper()).post {
            runCatching {
                bgWebView?.evaluateJavascript(
                    "if (typeof window.__fccCancelPendingSend === 'function') window.__fccCancelPendingSend($reqIdJs);",
                    null,
                )
            }
        }
        if (pendingTurn?.messageLink?.run?.isEdit == true && !turnCompleted) pageReadyOk = false
        if (requestMutex.isLocked) {
            runCatching { requestMutex.unlock() }
        }
    }
