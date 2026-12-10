package com.example.fcc.auth

import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebView

internal fun DeepSeekWebBridge.handleDeepSeekLoadError(error: WebResourceError?) {
    val desc = error?.description?.toString().orEmpty()
    logBuffer.warn("DeepSeek-Web", "Erro ao carregar página: $desc")
    pageReadyOk = false
    pageReadyDeferred?.complete(false)
}

internal fun DeepSeekWebBridge.handleDeepSeekRendererGone(view: WebView?): Boolean {
    logBuffer.warn("DeepSeek-Web", "WebView renderer encerrado; recriando")
    if (bgWebView === view) {
        bgWebView = null
        verificationUnavailable?.invoke()
    }
    pageReadyOk = false
    activeStreams.forEach { (_, channel) ->
        channel.trySend(DeepSeekStreamEvent.Error("A WebView do DeepSeek foi encerrada durante a resposta."))
    }
    pageReadyDeferred?.complete(false)
    pageReadyDeferred = null
    runCatching {
        (view?.parent as? ViewGroup)?.removeView(view)
        view?.destroy()
    }
    return true
}
