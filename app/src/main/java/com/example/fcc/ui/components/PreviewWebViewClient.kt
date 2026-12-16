package com.example.fcc.ui.components

import android.graphics.Bitmap
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

internal fun createPreviewWebViewClient(
    currentState: () -> PreviewLoadState,
    onLoadState: (PreviewLoadState) -> Unit,
    onError: (String) -> Unit,
): WebViewClient = object : WebViewClient() {
    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        if (currentState() != PreviewLoadState.CANCELLED) onLoadState(PreviewLoadState.LOADING)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        val target = view ?: return
        val generation = target.tag ?: return
        if (currentState() in setOf(PreviewLoadState.CANCELLED, PreviewLoadState.FAILED, PreviewLoadState.READY)) return
        target.postVisualStateCallback(0L, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) {
                if (target.tag == generation && currentState() !in setOf(PreviewLoadState.CANCELLED, PreviewLoadState.FAILED, PreviewLoadState.READY)) {
                    onLoadState(PreviewLoadState.READY)
                    com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "Prévia", "Quadro visual pronto | PreviewWebViewClient.kt:onPageFinished")
                }
            }
        })
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        if (request?.isForMainFrame == true && currentState() != PreviewLoadState.CANCELLED) {
            onLoadState(PreviewLoadState.FAILED)
            onError(error?.description?.toString() ?: "Erro ao carregar prévia.")
            com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Prévia",
                "Erro de carregamento | código=${error?.errorCode} | PreviewWebViewClient.kt:onReceivedError")
        }
    }

    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
        if (request?.isForMainFrame == true && currentState() != PreviewLoadState.CANCELLED) {
            val code = errorResponse?.statusCode ?: return
            onLoadState(PreviewLoadState.FAILED)
            onError("Não foi possível carregar a página (HTTP $code).")
            com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Prévia",
                "HTTP $code | PreviewWebViewClient.kt:onReceivedHttpError")
        }
    }
}
