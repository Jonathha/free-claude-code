package com.example.fcc.ui.components

import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

internal fun chatGptWebChromeClient(onProgress: (Int) -> Unit): WebChromeClient =
    object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgress(newProgress)
        }
    }

internal fun chatGptWebViewClient(onMaybeHandle: (String?) -> Boolean): WebViewClient =
    object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
        ): Boolean = onMaybeHandle(request?.url?.toString())

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            onMaybeHandle(url)
        }
    }
