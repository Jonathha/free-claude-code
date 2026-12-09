package com.example.fcc.ui.components

import android.webkit.WebView
import android.webkit.WebViewClient

internal fun releasePreviewWebView(view: WebView) {
    view.tag = null
    view.webChromeClient = null
    view.webViewClient = WebViewClient()
    view.stopLoading()
    view.destroy()
}
