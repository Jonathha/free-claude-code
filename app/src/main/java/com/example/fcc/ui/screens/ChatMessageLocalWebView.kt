package com.example.fcc.ui.screens

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

private const val CHAT_SELECTION_DOCUMENT = "https://fcc-chat.invalid/selection"

@Composable
internal fun ChatMessageLocalWebView(
    html: String,
    modifier: Modifier,
    onAction: (String) -> Unit,
) {
    val action = rememberUpdatedState(onAction)
    key(html) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = android.view.View.OVER_SCROLL_NEVER
                    settings.apply {
                        javaScriptEnabled = false
                        domStorageEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        setSupportMultipleWindows(false)
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val uri = request.url
                            if (request.isForMainFrame && uri.toString() == CHAT_SELECTION_DOCUMENT) return false
                            if (request.isForMainFrame && uri.scheme == "fcc-chat" && uri.host == "action") {
                                uri.lastPathSegment?.let { action.value(it) }
                            }
                            return true
                        }

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            if (request.isForMainFrame && request.url.toString() == CHAT_SELECTION_DOCUMENT)
                                WebResourceResponse("text/html", "UTF-8", html.byteInputStream(Charsets.UTF_8))
                            else WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    loadDataWithBaseURL(CHAT_SELECTION_DOCUMENT, html, "text/html", "UTF-8", null)
                }
            },
            onReset = null,
            onRelease = { view ->
                view.stopLoading()
                view.destroy()
            },
        )
    }
}
