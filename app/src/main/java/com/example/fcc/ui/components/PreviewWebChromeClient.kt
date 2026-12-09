package com.example.fcc.ui.components

import android.webkit.WebChromeClient
import android.webkit.WebView

internal fun createPreviewWebChromeClient(
    currentState: () -> PreviewLoadState,
    onLoadState: (PreviewLoadState) -> Unit,
): WebChromeClient = object : WebChromeClient() {
    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        if (currentState() in setOf(PreviewLoadState.CANCELLED, PreviewLoadState.FAILED, PreviewLoadState.READY)) return
        if (newProgress in 1..79) onLoadState(PreviewLoadState.LOADING)
        else if (newProgress in 80..99) onLoadState(PreviewLoadState.PROCESSING)
    }
}
