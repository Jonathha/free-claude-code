package com.example

import android.util.Base64
import android.view.MotionEvent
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalFccColors
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val settingsTemplates = ConcurrentHashMap<String, String>()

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
    val file = if (voice) "voice.html" else "home.html"
    val template by produceState<String?>(settingsTemplates[file], context, file) {
        value = settingsTemplates[file] ?: withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("fcc-settings/$file").bufferedReader().use { it.readText() }
                    .also { if (it.isNotEmpty()) settingsTemplates[file] = it }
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
    allowTextSelection: Boolean = false,
    onUrl: (String) -> Unit,
) {
    val background = LocalFccColors.current.bg.toArgb()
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
                    setBackgroundColor(background)
                    setOnLongClickListener {
                        val hit = hitTestResult
                        !allowTextSelection || hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                            hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                            hit.extra?.startsWith("fcc-memory://action/") == true ||
                            hit.extra?.startsWith("fcc-settings://action/") == true
                    }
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
                    setOnTouchListener { _, event ->
                        if (!restored && event.actionMasked == MotionEvent.ACTION_DOWN) {
                            restored = true
                            saveScroll(scrollY)
                        }
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (request.isForMainFrame) action(request.url.toString())
                            return true
                        }

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            if (request.isForMainFrame && request.url.scheme == "data") null
                            else WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

                        override fun onPageFinished(view: WebView, url: String) {
                            view.postVisualStateCallback(0L, object : WebView.VisualStateCallback() {
                                override fun onComplete(requestId: Long) {
                                    if (view.isAttachedToWindow && !restored) {
                                        view.scrollTo(0, restoreY)
                                        restored = true
                                        saveScroll(view.scrollY)
                                    }
                                }
                            })
                        }
                    }
                    loadData(Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP), "text/html", "base64")
                }
            },
            onReset = null,
            onRelease = { view ->
                view.setOnScrollChangeListener(null)
                view.setOnLongClickListener(null)
                view.setOnTouchListener(null)
                view.stopLoading()
                view.destroy()
            },
        )
    }
}
