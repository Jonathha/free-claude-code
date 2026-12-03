package com.example.fcc.ui.components

import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

@Composable
internal fun PreviewWebViewCleanup(artifactId: String, currentWebView: () -> WebView?, onCancelled: () -> Unit, onCleared: () -> Unit) {
    DisposableEffect(artifactId) {
        onDispose {
            onCancelled()
            currentWebView()?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            onCleared()
        }
    }
}
