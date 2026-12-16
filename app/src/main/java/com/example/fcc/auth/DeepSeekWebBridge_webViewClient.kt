package com.example.fcc.auth

import android.graphics.Bitmap
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

internal fun DeepSeekWebBridge.createDeepSeekWebViewClient(): WebViewClient {
    val bridge = this
    return object : WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (view === bridge.bgWebView) bridge.pageReadyOk = false
            if (isDeepSeekWebOrigin(url) && isDeepSeekWebOrigin(view?.url)) {
                view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
            }
        }

        override fun onPageCommitVisible(view: WebView?, url: String?) {
            if (isDeepSeekWebOrigin(url) && isDeepSeekWebOrigin(view?.url)) {
                view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) = bridge.handleDeepSeekPageFinished(view, url)

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (request?.isForMainFrame == true) bridge.handleDeepSeekLoadError(error)
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean =
            bridge.handleDeepSeekRendererGone(view)
    }
}
