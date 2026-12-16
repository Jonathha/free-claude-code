package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun PreviewWebView(
    html: String, artifactId: String, reloadNonce: Int, currentLoadState: () -> PreviewLoadState,
    onLoadState: (PreviewLoadState) -> Unit, onError: (String) -> Unit,
    modifier: Modifier,
) {
    val latestState = rememberUpdatedState(currentLoadState)
    val latestOnLoadState = rememberUpdatedState(onLoadState)
    val latestOnError = rememberUpdatedState(onError)
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#141414"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                webChromeClient = createPreviewWebChromeClient({ latestState.value() }, { latestOnLoadState.value(it) })
                webViewClient = createPreviewWebViewClient({ latestState.value() }, { latestOnLoadState.value(it) }, { latestOnError.value(it) })
                tag = "$artifactId:$reloadNonce"
                onLoadState(PreviewLoadState.LOADING)
                loadDataWithBaseURL("https://preview.local/", html, "text/html", "UTF-8", null)
            }
        },
        update = { view ->
            val tagKey = "$artifactId:$reloadNonce"
            if (view.tag != tagKey) {
                view.stopLoading()
                view.tag = tagKey
                onLoadState(PreviewLoadState.LOADING)
                view.loadDataWithBaseURL("https://preview.local/", html, "text/html", "UTF-8", null)
            }
        },
        onReset = null,
        onRelease = ::releasePreviewWebView,
        modifier = modifier.fillMaxSize(),
    )
}
