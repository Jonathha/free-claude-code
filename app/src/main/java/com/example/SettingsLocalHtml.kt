package com.example

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsLocalHtml(
    voice: Boolean,
    dark: Boolean,
    themeMode: String,
    initialScroll: () -> Int = { 0 },
    onScroll: (Int) -> Unit = {},
    onAction: (AppSettingsAction) -> Unit,
) {
    val context = LocalContext.current
    val template by produceState<String?>(null, context, voice) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = if (voice) "voice.html" else "home.html"
                context.assets.open("fcc-settings/$file").bufferedReader().use { it.readText() }
            }.getOrDefault("")
        }
    }
    val source = template ?: return
    if (source.isEmpty()) {
        Text("Não foi possível abrir esta tela.")
        return
    }
    val html = remember(source, dark, themeMode) { settingsHtml(source, dark, themeMode) }
    SettingsHtmlView(
        html = html,
        initialScroll = initialScroll,
        onScroll = onScroll,
        onUrl = { url -> AppSettingsAction.fromUrl(url)?.let(onAction) },
    )
}

@Composable
internal fun SettingsHtmlView(
    html: String,
    initialScroll: () -> Int = { 0 },
    onScroll: (Int) -> Unit = {},
    onUrl: (String) -> Unit,
) {
    val action by rememberUpdatedState(onUrl)
    val readScroll by rememberUpdatedState(initialScroll)
    val saveScroll by rememberUpdatedState(onScroll)
    key(html) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    val restoreY = readScroll()
                    var restored = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    isHorizontalScrollBarEnabled = false
                    isVerticalScrollBarEnabled = false
                    overScrollMode = android.view.View.OVER_SCROLL_NEVER
                    settings.apply {
                        javaScriptEnabled = false
                        domStorageEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        setSupportMultipleWindows(false)
                    }
                    setOnScrollChangeListener { _, _, y, _, _ -> if (restored) saveScroll(y) }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (request.isForMainFrame) action(request.url.toString())
                            return true
                        }

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                            WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

                        override fun onPageFinished(view: WebView, url: String) {
                            view.post {
                                if (view.isAttachedToWindow && !restored) {
                                    view.scrollTo(0, restoreY)
                                    restored = true
                                }
                            }
                        }
                    }
                    loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                }
            },
            onReset = null,
            onRelease = { view ->
                view.setOnScrollChangeListener(null)
                view.stopLoading()
                view.destroy()
            },
        )
    }
}
