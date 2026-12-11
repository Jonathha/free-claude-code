package com.example.fcc.ui.components

import android.widget.FrameLayout
import android.webkit.CookieManager
import android.webkit.WebView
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.fcc.FccRuntime
import com.example.fcc.auth.WebAccountAuthManager
import com.example.fcc.auth.attachLoginHost
import com.example.fcc.auth.detachVisibleHost
import com.example.fcc.auth.isDeepSeekWebOrigin
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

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
    val context = LocalContext.current
    val bridge = remember(context) { FccRuntime.get(context).deepSeekWebBridge }
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnSessionReady by rememberUpdatedState(onSessionReady)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captured by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var pageVisible by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    fun attachLoginPage(host: FrameLayout) {
        bridge.detachVisibleHost(host)
        webViewRef = null
        if (!bridge.attachLoginHost(host) {
            webViewRef = null
            loadError = "A página do DeepSeek foi interrompida. Toque em Tentar novamente."
        }) {
            loadError = "A página do DeepSeek está em uso. Tente novamente após fechar a outra tela."
            return
        }
        val view = bridge.bgWebView ?: run {
            bridge.detachVisibleHost(host)
            loadError = "Não foi possível abrir a página do DeepSeek."
            return
        }
        webViewRef = view
        host.tag = reloadNonce
        view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
    }

    LaunchedEffect(webViewRef, captured, reloadNonce) {
        val view = webViewRef ?: return@LaunchedEffect
        val currentReload = reloadNonce
        var elapsed = 0
        while (!captured && webViewRef === view) {
            latestOnProgress(view.progress)
            val url = view.url
            if (isDeepSeekWebOrigin(url)) {
                view.evaluateJavascript(DEEPSEEK_LOGIN_PROBE_JS) { result ->
                    if (captured || webViewRef !== view || reloadNonce != currentReload || view.url != url) {
                        return@evaluateJavascript
                    }
                    val status = runCatching { Json.parseToJsonElement(result).jsonObject }.getOrNull()
                        ?: return@evaluateJavascript
                    if ((status["visible"] as? JsonPrimitive)?.booleanOrNull == true) {
                        pageVisible = true
                        if (loadError?.startsWith("A página do DeepSeek não apareceu") == true) loadError = null
                    }
                    val token = (status["token"] as? JsonPrimitive)?.contentOrNull
                    if (!token.isNullOrBlank()) {
                        captured = true
                        runCatching { CookieManager.getInstance().flush() }
                        val label = (status["label"] as? JsonPrimitive)?.contentOrNull ?: "Conta DeepSeek"
                        latestOnSessionReady(token, label)
                    }
                }
            } else if (url?.startsWith("https://") == true && view.progress >= 80) {
                pageVisible = true
            }
            if (elapsed >= 20_000 && !pageVisible && loadError == null) {
                loadError = "A página do DeepSeek não apareceu. Toque em Tentar novamente."
            }
            delay(1200)
            elapsed += 1200
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).also(::attachLoginPage)
            },
            update = { host ->
                if (host.tag != reloadNonce) {
                    host.tag = reloadNonce
                    if (reloadNonce > 0) {
                        loadError = null
                        pageVisible = false
                        val view = webViewRef
                        if (view?.parent === host) view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                        else attachLoginPage(host)
                    }
                }
            },
            onReset = null,
            onRelease = { host ->
                webViewRef = null
                runCatching { CookieManager.getInstance().flush() }
                bridge.detachVisibleHost(host)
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

private val DEEPSEEK_LOGIN_PROBE_JS = """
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
  var visible = !!document.body && document.body.childElementCount > 0 &&
    (!!document.querySelector('input,button,textarea') || !!document.body.innerText.trim());
  function isLoginRoute() {
    return location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1;
  }
  if (isLoginRoute()) return { visible: visible };
  var token = extractToken();
  var session = window.__fccDsVerifiedLogin;
  if (session && token && session.token === token) {
    return { visible: visible, token: token, label: session.label };
  }
  if (token && !window.__fccDsChecking && window.__fccDsAttemptedToken !== token) {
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
      if (ok && extractToken() === token && !isLoginRoute()) {
        window.__fccDsVerifiedLogin = { token: token,
          label: String(biz.email || biz.mobile_number || biz.name || 'Conta DeepSeek') };
      }
    }).catch(function() {
      // A new explicit login or page reload is required before checking this token again.
    }).finally(function() {
      window.__fccDsChecking = false;
    });
  }
  return { visible: visible };
})();
""".trimIndent()
