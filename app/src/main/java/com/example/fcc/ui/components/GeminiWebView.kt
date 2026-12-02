package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.fcc.auth.WebAccountAuthManager
import com.example.fcc.auth.WebAuthState

private val GEMINI_KEY_REGEX = Regex("""AIza[0-9A-Za-z_-]{33,45}""")

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GeminiWebView(
    modifier: Modifier,
    webAuthState: WebAuthState,
    onProgress: (Int) -> Unit,
    onConnectKey: (String) -> Unit,
) {
    val context = LocalContext.current
    val latestAuthState by rememberUpdatedState(webAuthState)
    val latestOnConnectKey by rememberUpdatedState(onConnectKey)
    val attemptedKeys = remember { mutableSetOf<String>() }
    var lastSubmittedKey by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun submitCapturedText(raw: String?, fromUserCopy: Boolean) {
        val key = raw?.let { GEMINI_KEY_REGEX.find(it)?.value } ?: return
        val state = latestAuthState
        if (state is WebAuthState.InProgress || state is WebAuthState.Connected) return
        if (!fromUserCopy && !attemptedKeys.add(key)) return
        if (fromUserCopy && key == lastSubmittedKey && state !is WebAuthState.Failed) return
        lastSubmittedKey = key
        attemptedKeys.add(key)
        latestOnConnectKey(key)
    }

    DisposableEffect(context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            val clipText = runCatching {
                clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(context)?.toString()
            }.getOrNull()
            submitCapturedText(clipText, fromUserCopy = true)
        }
        clipboard?.addPrimaryClipChangedListener(listener)
        onDispose {
            clipboard?.removePrimaryClipChangedListener(listener)
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.stopLoading()
            webViewRef?.destroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                webViewRef = this
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.userAgentString = settings.userAgentString.replace("; wv", "")
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onKeyCaptured(raw: String, fromCopy: Boolean) {
                            post { submitCapturedText(raw, fromUserCopy = fromCopy) }
                        }
                    },
                    "FccGeminiBridge",
                )
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgress(newProgress)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(
                        view: WebView?,
                        url: String?,
                        favicon: android.graphics.Bitmap?,
                    ) {
                        if (isAiStudioUrl(url)) {
                            view?.evaluateJavascript(AI_STUDIO_CAPTURE_JS, null)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        runCatching { CookieManager.getInstance().flush() }
                        if (isAiStudioUrl(url)) {
                            view?.evaluateJavascript(AI_STUDIO_CAPTURE_JS, null)
                        }
                    }
                }
                loadUrl(WebAccountAuthManager.GEMINI_AISTUDIO_KEY_URL)
            }
        },
    )
}

private fun isAiStudioUrl(url: String?): Boolean {
    val host = runCatching { Uri.parse(url.orEmpty()).host.orEmpty() }.getOrDefault("")
    return host == "aistudio.google.com" || host.endsWith(".aistudio.google.com")
}

private const val AI_STUDIO_CAPTURE_JS = """
(function() {
  var keyRe = /AIza[0-9A-Za-z_-]{33,45}/;
  function send(raw, fromCopy) {
    if (!raw || typeof raw !== 'string') return false;
    var m = raw.match(keyRe);
    if (m && m[0] && window.FccGeminiBridge) {
      window.__fccKeySent = true;
      window.FccGeminiBridge.onKeyCaptured(m[0], !!fromCopy);
      return true;
    }
    return false;
  }
  function scanDom() {
    if (window.__fccKeySent) return;
    try {
      if (document.body && send(document.body.innerText, false)) return;
      var inputs = document.querySelectorAll('input, textarea, code, pre');
      for (var i = 0; i < inputs.length; i++) {
        var el = inputs[i];
        if (send(el.value || el.textContent, false)) return;
      }
    } catch (e) {}
  }
  function tryAutoCopyExistingKeyRow() {
    if (window.__fccKeySent || window.__fccAutoCopyTried) return;
    if (!location.pathname || location.pathname.indexOf('apikey') === -1) return;
    try {
      var rows = document.querySelectorAll('tr, [role="row"], mat-row');
      for (var i = 0; i < rows.length; i++) {
        var rowText = rows[i].innerText || rows[i].textContent || '';
        if (rowText.indexOf('AIza') === -1) continue;
        var btns = rows[i].querySelectorAll('button');
        for (var j = 0; j < btns.length; j++) {
          var b = btns[j];
          var label = ((b.getAttribute('aria-label') || '') + ' ' + (b.innerText || b.textContent || '')).toLowerCase();
          if (label.indexOf('delete') !== -1 || label.indexOf('excluir') !== -1 ||
              label.indexOf('edit') !== -1 || label.indexOf('revoke') !== -1) continue;
          if (label.indexOf('copy') !== -1 || label.indexOf('copiar') !== -1 ||
              label.indexOf('content_copy') !== -1) {
            window.__fccAutoCopyTried = true;
            b.click();
            return;
          }
        }
      }
    } catch (e) {}
  }
  if (!window.__fccGeminiHooked) {
    window.__fccGeminiHooked = true;
    try {
      var origFetch = window.fetch;
      if (typeof origFetch === 'function') {
        window.fetch = function() {
          return origFetch.apply(this, arguments).then(function(resp) {
            try { resp.clone().text().then(function(t) { send(t, false); }).catch(function(){}); } catch (e) {}
            return resp;
          });
        };
      }
    } catch (e) {}
    try {
      var origSend = XMLHttpRequest.prototype.send;
      XMLHttpRequest.prototype.send = function() {
        this.addEventListener('load', function() {
          try { if (typeof this.responseText === 'string') send(this.responseText, false); } catch (e) {}
        });
        return origSend.apply(this, arguments);
      };
    } catch (e) {}
    try {
      if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
        var origWrite = navigator.clipboard.writeText.bind(navigator.clipboard);
        var wrappedWrite = function(text) {
          send(String(text || ''), true);
          return Promise.resolve(origWrite(text)).catch(function() { return undefined; });
        };
        try {
          Object.defineProperty(navigator.clipboard, 'writeText', { value: wrappedWrite, configurable: true });
        } catch (e) {
          navigator.clipboard.writeText = wrappedWrite;
        }
      }
    } catch (e) {}
    try {
      document.addEventListener('copy', function() {
        try {
          var sel = window.getSelection ? String(window.getSelection()) : '';
          send(sel, true);
        } catch (e) {}
      }, true);
    } catch (e) {}
  }
  if (!window.__fccObsAttached) {
    try {
      var root = document.documentElement || document.body;
      if (root) {
        window.__fccObsAttached = true;
        var timer = null;
        var obs = new MutationObserver(function() {
          if (window.__fccKeySent) return;
          clearTimeout(timer);
          timer = setTimeout(function() {
            scanDom();
            tryAutoCopyExistingKeyRow();
          }, 450);
        });
        obs.observe(root, { childList: true, subtree: true, characterData: true });
      }
    } catch (e) {}
  }
  scanDom();
  setTimeout(function() { scanDom(); tryAutoCopyExistingKeyRow(); }, 1200);
})();
"""

