package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ChatGptWebView(
    authUrl: String,
    modifier: Modifier,
    onProgress: (Int) -> Unit,
    onMaybeHandle: (String?) -> Boolean,
) {
    val latestProgress = rememberUpdatedState(onProgress)
    val latestHandler = rememberUpdatedState(onMaybeHandle)
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.userAgentString = settings.userAgentString.replace("; wv", "")
                webChromeClient = chatGptWebChromeClient { latestProgress.value(it) }
                webViewClient = chatGptWebViewClient { latestHandler.value(it) }
                tag = authUrl
                loadUrl(authUrl)
            }
        },
        update = { view ->
            if (view.tag != authUrl) {
                view.stopLoading()
                view.tag = authUrl
                view.loadUrl(authUrl)
            }
        },
        onReset = null,
        onRelease = { view ->
            view.stopLoading()
            view.destroy()
        },
    )
}
