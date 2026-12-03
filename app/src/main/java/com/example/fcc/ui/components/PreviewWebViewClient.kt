package com.example.fcc.ui.components

import android.graphics.Bitmap
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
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
        if (currentState() != PreviewLoadState.CANCELLED && currentState() != PreviewLoadState.FAILED) {
            onLoadState(PreviewLoadState.READY)
        }
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        if (request?.isForMainFrame == true && currentState() != PreviewLoadState.CANCELLED) {
            onLoadState(PreviewLoadState.FAILED)
            onError(error?.description?.toString() ?: "Erro ao carregar prévia.")
        }
    }
}
