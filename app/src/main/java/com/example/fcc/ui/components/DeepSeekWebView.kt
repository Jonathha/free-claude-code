package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.fcc.auth.WebAccountAuthManager
import com.example.ui.theme.LocalFccColors
import com.example.fcc.auth.isDeepSeekWebOrigin

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun DeepSeekWebView(
    modifier: Modifier,
    onProgress: (Int) -> Unit,
    onSessionReady: (token: String, label: String) -> Unit,
    manualVerification: Boolean = false,
) {
    if (manualVerification) {
        DeepSeekSessionWebView(modifier)
        return
    }
    val colors = LocalFccColors.current
    val latestOnSessionReady by rememberUpdatedState(onSessionReady)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captured by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var pageVisible by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(Color.WHITE)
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
                            fun onSessionCaptured(token: String, label: String) {
                                post {
                                    if (!captured && token.isNotBlank() && isDeepSeekWebOrigin(webViewRef?.url)) {
                                        captured = true
                                        runCatching { CookieManager.getInstance().flush() }
                                        latestOnSessionReady(token, label)
                                    }
                                }
                            }
                        },
                        "FccDeepSeekLogin",
                    )
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            onProgress(newProgress)
                            if (newProgress >= 80) {
                                pageVisible = true
                            }
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loadError = null
                            if (isDeepSeekWebOrigin(url) && isDeepSeekWebOrigin(view?.url)) {
                                view?.evaluateJavascript(buildLoginWatchJs(), null)
                            }
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            pageVisible = true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageVisible = true
                            runCatching { CookieManager.getInstance().flush() }
                            if (isDeepSeekWebOrigin(url) && isDeepSeekWebOrigin(view?.url)) {
                                view?.evaluateJavascript(buildLoginWatchJs(), null)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                loadError = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                    ?: "Não foi possível carregar o DeepSeek Web."
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            loadError = "A visualização web foi reiniciada. Toque para tentar novamente."
                            return true
                        }
                    }
                    loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                }
            },
            update = { view ->
                if (view.tag != reloadNonce) {
                    view.tag = reloadNonce
                    if (reloadNonce > 0) {
                        loadError = null
                        pageVisible = false
                        view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                    }
                }
            },
            onReset = null,
            onRelease = { view ->
                if (webViewRef === view) webViewRef = null
                runCatching { CookieManager.getInstance().flush() }
                view.stopLoading()
                view.destroy()
            },
        )

        if (!pageVisible || loadError != null) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = colors.bg,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val errMsg = loadError
                    if (errMsg == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = colors.info,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.error,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { reloadNonce++ },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                            ) {
                                Text("Tentar novamente")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildLoginWatchJs(): String = """
(function() {
  if (location.origin !== 'https://chat.deepseek.com') return;
  function extractToken() {
    try {
      var raw = localStorage.getItem('userToken') || '';
      if (!raw) return '';
      if (raw.charAt(0) === '{') {
        var obj = JSON.parse(raw);
        return (obj && obj.value) ? String(obj.value) : '';
      }
      return String(raw);
    } catch (e) {
      return '';
    }
  }
  if (!window.__fccDsLoginInit) {
    window.__fccDsLoginInit = true;
    window.__fccDsAttemptedToken = null;
    window.__fccDsLoginSent = false;
    window.__fccDsChecking = false;
  }
  function checkSession() {
    if (window.__fccDsLoginSent || window.__fccDsChecking) return;
    if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) return;
    var token = extractToken();
    if (!token || window.__fccDsAttemptedToken === token) return;
    window.__fccDsAttemptedToken = token;
    window.__fccDsChecking = true;
    fetch('https://chat.deepseek.com/api/v0/users/current', {
      method: 'GET',
      credentials: 'include',
      headers: { 'authorization': 'Bearer ' + token }
    }).then(function(resp) {
      if (!resp.ok) throw new Error('HTTP ' + resp.status);
      return resp.json();
    }).then(function(json) {
      var biz = (json && json.data && json.data.biz_data) || (json && json.data) || {};
      var ok = (json && json.code === 0) || !!(biz && (biz.email || biz.mobile_number || biz.id));
      if (ok && extractToken() === token && window.FccDeepSeekLogin &&
          location.pathname.indexOf('sign_in') === -1 && location.pathname.indexOf('/login') === -1) {
        var label = biz.email || biz.mobile_number || biz.name || 'Conta DeepSeek';
        window.__fccDsLoginSent = true;
        clearInterval(window.__fccDsLoginTimer);
        window.FccDeepSeekLogin.onSessionCaptured(token, String(label));
      }
    }).catch(function() {
      // A new explicit login or page reload is required before checking this token again.
    }).finally(function() {
      window.__fccDsChecking = false;
    });
  }
  if (!window.__fccDsLoginTimer) {
    window.__fccDsLoginTimer = setInterval(checkSession, 1200);
  }
  checkSession();
})();
""".trimIndent()
