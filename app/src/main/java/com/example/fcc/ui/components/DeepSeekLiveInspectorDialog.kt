package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fcc.auth.WebAccountAuthManager
import com.example.ui.theme.LocalFccColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun DeepSeekLiveInspectorDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFccColors.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(WebAccountAuthManager.DEEPSEEK_WEB_URL) }
    var inspectedLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var showLogsTab by remember { mutableStateOf(false) }

    fun appendInspectorLog(msg: String) {
        inspectedLogs = (inspectedLogs + "[${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())}] $msg").takeLast(300)
    }

    DisposableEffect(Unit) {
        appendInspectorLog("DeepSeek Live Inspector aberto.")
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.stopLoading()
            webViewRef?.destroy()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(color = colors.panel, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "DeepSeek Web Inspector",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { showLogsTab = !showLogsTab },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (showLogsTab) colors.info else colors.panel,
                                contentColor = if (showLogsTab) colors.bg else colors.textStrong,
                            ),
                        ) {
                            Text(if (showLogsTab) "Ver Web" else "Ver Logs (${inspectedLogs.size})")
                        }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Recarregar", tint = colors.textStrong)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = colors.textStrong)
                        }
                    }
                }

                // Content: WebView or Inspector Logs
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (!showLogsTab) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webViewRef = this
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.databaseEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                                    addJavascriptInterface(
                                        object {
                                            @JavascriptInterface
                                            fun onJsLog(msg: String) {
                                                appendInspectorLog("JS: $msg")
                                            }

                                            @JavascriptInterface
                                            fun onNetworkEvent(desc: String) {
                                                appendInspectorLog("FETCH: $desc")
                                            }
                                        },
                                        "FccInspector",
                                    )

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                            val msg = consoleMessage?.message().orEmpty()
                                            appendInspectorLog("Console [${consoleMessage?.messageLevel()}]: $msg")
                                            return super.onConsoleMessage(consoleMessage)
                                        }
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            currentUrl = url.orEmpty()
                                            appendInspectorLog("Page started: $url")
                                            view?.evaluateJavascript(INSPECTOR_HOOK_JS, null)
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            currentUrl = url.orEmpty()
                                            appendInspectorLog("Page finished: $url")
                                            view?.evaluateJavascript(INSPECTOR_HOOK_JS, null)
                                            runCatching { CookieManager.getInstance().flush() }
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?,
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                appendInspectorLog("WebError: ${error?.description}")
                                            }
                                        }
                                    }
                                    loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                                }
                            },
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize().background(colors.bg).padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        val combined = inspectedLogs.joinToString("\n")
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("DeepSeek Inspector Logs", combined))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Copiar Todos os Logs")
                                }
                                Button(
                                    onClick = { inspectedLogs = emptyList() },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.panel),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Limpar")
                                }
                            }
                            HorizontalDivider(color = colors.line)
                            val listState = rememberLazyListState()
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(inspectedLogs) { logLine ->
                                    Text(
                                        text = logLine,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = colors.textStrong,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val INSPECTOR_HOOK_JS = """
(function() {
  if (window.__fccInspectorHooked) return;
  window.__fccInspectorHooked = true;
  var origFetch = window.fetch;
  if (typeof origFetch === 'function') {
    window.fetch = function(input, init) {
      var url = typeof input === 'string' ? input : (input && input.url) || '';
      if (url.indexOf('deepseek.com') !== -1) {
        window.FccInspector && window.FccInspector.onNetworkEvent('Fetch: ' + url + ' (method=' + (init && init.method || 'GET') + ')');
        if (init && init.body) {
          try {
            window.FccInspector && window.FccInspector.onNetworkEvent('Body: ' + String(init.body).slice(0, 400));
          } catch(e) {}
        }
      }
      return origFetch.apply(this, arguments).then(function(resp) {
        if (url.indexOf('deepseek.com') !== -1) {
          window.FccInspector && window.FccInspector.onNetworkEvent('Response ' + url + ' -> status ' + resp.status);
        }
        return resp;
      }).catch(function(err) {
        if (url.indexOf('deepseek.com') !== -1) {
          window.FccInspector && window.FccInspector.onNetworkEvent('FetchError ' + url + ' -> ' + String(err));
        }
        throw err;
      });
    };
  }
})();
"""
