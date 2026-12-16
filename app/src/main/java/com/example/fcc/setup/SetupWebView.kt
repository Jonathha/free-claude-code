package com.example.fcc.setup

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

internal const val SETUP_PAGE = "file:///android_asset/setup/index.html"
private const val RETRY = "fcc-setup://retry"

@SuppressLint("SetJavaScriptEnabled")
internal fun createSetupWebView(
    activity: Activity, onLoaded: () -> Unit, onRetry: () -> Unit, onFailure: () -> Unit,
): WebView = WebView(activity).apply {
    setBackgroundColor(Color.rgb(21, 21, 19))
    isHorizontalScrollBarEnabled = false
    overScrollMode = android.view.View.OVER_SCROLL_NEVER
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = false
        allowFileAccess = false
        allowContentAccess = false
        allowFileAccessFromFileURLs = false
        allowUniversalAccessFromFileURLs = false
        blockNetworkLoads = true
        setSupportMultipleWindows(false)
    }
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (request.isForMainFrame && request.url.toString() == RETRY) onRetry()
            return request.url.toString() != SETUP_PAGE
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val allowed = request.url.toString() in setOf(
                SETUP_PAGE, "file:///android_asset/setup/setup.css", "file:///android_asset/setup/setup.js",
            )
            return if (allowed) null else WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (url == SETUP_PAGE) onLoaded()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) view.post { onFailure() }
        }
    }
}
