package com.example.fcc.auth

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.DeepSeekWebSseRelay
import com.example.fcc.proxy.ProxyDispatchResult
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.anthropicToClient
import com.example.fcc.proxy.emitAggregatedStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.lang.ref.WeakReference
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private sealed interface DeepSeekStreamEvent {
    data object Open : DeepSeekStreamEvent
    data class Line(val line: String) : DeepSeekStreamEvent
    data object Done : DeepSeekStreamEvent
    data class Error(val message: String, val isAuthError: Boolean = false) : DeepSeekStreamEvent
}

class DeepSeekWebBridge(
    private val context: Context,
    private val configStore: SecureConfigStore,
    private val logBuffer: ProxyLogBuffer,
) {
    private val requestMutex = Mutex()
    private val activeStreams = ConcurrentHashMap<String, Channel<DeepSeekStreamEvent>>()

    @Volatile
    private var bgWebView: WebView? = null

    @Volatile
    private var hostContainerRef: WeakReference<ViewGroup>? = null

    @Volatile
    private var pageReadyDeferred: CompletableDeferred<Boolean>? = null

    @Volatile
    private var pageReadyOk: Boolean = false

    @Volatile
    private var authReloadedOnce = false

    fun attachHostContainer(host: ViewGroup) {
        hostContainerRef = WeakReference(host)
        val wv = bgWebView ?: return
        attachToHostIfAvailable(wv)
    }

    fun detachHostContainer(host: ViewGroup) {
        if (hostContainerRef?.get() === host) {
            hostContainerRef = null
        }
        val wv = bgWebView ?: return
        if (wv.parent === host) {
            runCatching { host.removeView(wv) }
        }
    }

    fun warmUp() {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching {
                val wv = ensureWebViewOnMain()
                authReloadedOnce = false
                pageReadyOk = false
                pageReadyDeferred = CompletableDeferred()
                wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
            }
        }
    }

    internal suspend fun dispatch(
        clientFormat: ClientWireFormat,
        sourceAsAnthropic: JsonObject,
        target: ModelTarget,
        requestedModel: String,
        stream: Boolean,
    ): AttemptResult {
        val cfg = configStore.current()
        if (cfg.deepseekWebToken.isBlank()) {
            return AttemptResult.HttpError(401, "Conta DeepSeek Web não conectada.")
        }

        requestMutex.lock()
        val reqId = UUID.randomUUID().toString().take(12)
        val channel = Channel<DeepSeekStreamEvent>(Channel.UNLIMITED)
        activeStreams[reqId] = channel

        try {
            val loaded = ensureLoadedReady()
            if (!loaded) {
                cleanupRequest(reqId)
                return AttemptResult.NetworkError("Não foi possível carregar chat.deepseek.com em segundo plano.")
            }

            val terminal = if (stream && clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES) {
                DeepSeekWebTerminal.forRequest(sourceAsAnthropic, reqId)
            } else {
                null
            }
            val promptText = buildDeepSeekWebPrompt(sourceAsAnthropic, terminal)
            val thinking = target.modelId.contains("reasoner", ignoreCase = true) ||
                target.modelId.contains("r1", ignoreCase = true) ||
                target.modelId.contains("thinking", ignoreCase = true) ||
                target.reasoning in setOf(
                    ReasoningPreference.HIGH,
                    ReasoningPreference.XHIGH,
                    ReasoningPreference.MAX,
                )

            val reqIdJs = JsonPrimitive(reqId).toString()
            val promptJs = JsonPrimitive(promptText).toString()
            val tokenJs = JsonPrimitive(cfg.deepseekWebToken).toString()
            withContext(Dispatchers.Main) {
                val wv = ensureWebViewOnMain()
                wv.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                wv.evaluateJavascript(
                    "(function(){if(typeof window.__fccSendPrompt!=='function')return 'missing';window.__fccSendPrompt($reqIdJs, $promptJs, $thinking, $tokenJs);return 'queued';})()",
                ) { result ->
                    if (result != "\"queued\"") {
                        activeStreams[reqId]?.trySend(
                            DeepSeekStreamEvent.Error("O controlador da interface do DeepSeek não foi inicializado no WebView.")
                        )
                    }
                }
            }

            val firstEvent = withTimeoutOrNull(30_000L) { channel.receive() }
            when (firstEvent) {
                null -> {
                    cleanupRequest(reqId)
                    return AttemptResult.NetworkError("Tempo esgotado aguardando início da resposta do DeepSeek Web.")
                }
                is DeepSeekStreamEvent.Error -> {
                    cleanupRequest(reqId)
                    val code = if (firstEvent.isAuthError) 401 else 502
                    return AttemptResult.HttpError(code, firstEvent.message)
                }
                is DeepSeekStreamEvent.Done -> {
                    cleanupRequest(reqId)
                    return AttemptResult.HttpError(502, "DeepSeek Web encerrou sem resposta.")
                }
                is DeepSeekStreamEvent.Open, is DeepSeekStreamEvent.Line -> {
                    if (!stream) {
                        return collectNonStreaming(
                            reqId = reqId,
                            channel = channel,
                            firstEvent = firstEvent,
                            clientFormat = clientFormat,
                            target = target,
                            requestedModel = requestedModel,
                        )
                    }
                    return AttemptResult.Success(
                        ProxyDispatchResult.SseSuccess(target.providerId, target.modelId) { emitLine ->
                            try {
                                streamToClient(
                                    channel = channel,
                                    firstEvent = firstEvent,
                                    clientFormat = clientFormat,
                                    requestedModel = requestedModel,
                                    terminal = terminal,
                                    emitLine = emitLine,
                                )
                            } finally {
                                cleanupRequest(reqId)
                            }
                        }
                    )
                }
            }
        } catch (ce: CancellationException) {
            cleanupRequest(reqId)
            throw ce
        } catch (e: Exception) {
            cleanupRequest(reqId)
            return AttemptResult.NetworkError(e.message ?: "Erro no proxy WebView DeepSeek")
        }
    }

    private suspend fun streamToClient(
        channel: Channel<DeepSeekStreamEvent>,
        firstEvent: DeepSeekStreamEvent,
        clientFormat: ClientWireFormat,
        requestedModel: String,
        terminal: DeepSeekWebTerminal?,
        emitLine: suspend (String) -> Unit,
    ) {
        if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES) {
            val relay = DeepSeekWebSseRelay(requestedModel, terminal, emitLine)
            relay.start()
            if (firstEvent is DeepSeekStreamEvent.Line && !relay.onSseLine(firstEvent.line)) {
                relay.streamErrorMessage?.let { emitAnthropicErrorEvent(it, emitLine) }
                return
            }
            while (true) {
                val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() }
                if (ev == null) {
                    if (relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                        emitAnthropicErrorEvent("Tempo esgotado recebendo stream do DeepSeek Web.", emitLine)
                        return
                    }
                    break
                }
                when (ev) {
                    is DeepSeekStreamEvent.Line -> {
                        if (!relay.onSseLine(ev.line)) {
                            val err = relay.streamErrorMessage
                            if (err != null && relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                                emitAnthropicErrorEvent(err, emitLine)
                                return
                            }
                            break
                        }
                    }
                    is DeepSeekStreamEvent.Done -> {
                        relay.finish()
                        return
                    }
                    is DeepSeekStreamEvent.Error -> {
                        logBuffer.warn("DeepSeek-Web", ev.message)
                        if (relay.collectedText.isEmpty() && relay.collectedThinking.isEmpty()) {
                            emitAnthropicErrorEvent(ev.message, emitLine)
                            return
                        }
                        relay.finish()
                        return
                    }
                    is DeepSeekStreamEvent.Open -> Unit
                }
            }
            relay.finish()
            return
        }

        val sink = DeepSeekWebSseRelay(requestedModel) {}
        if (firstEvent is DeepSeekStreamEvent.Line) sink.onSseLine(firstEvent.line)
        while (true) {
            val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() } ?: break
            when (ev) {
                is DeepSeekStreamEvent.Line -> if (!sink.onSseLine(ev.line)) break
                is DeepSeekStreamEvent.Done -> break
                is DeepSeekStreamEvent.Error -> {
                    logBuffer.warn("DeepSeek-Web", ev.message)
                    break
                }
                is DeepSeekStreamEvent.Open -> Unit
            }
        }
        val textOut = sink.collectedText.toString().ifBlank { sink.streamErrorMessage.orEmpty() }
        emitAggregatedStream(clientFormat, requestedModel, textOut, emitLine)
    }

    private suspend fun emitAnthropicErrorEvent(message: String, emitLine: suspend (String) -> Unit) {
        val errObj = buildJsonObject {
            put("type", "error")
            put("error", buildJsonObject {
                put("type", "api_error")
                put("message", message)
            })
        }
        emitLine("event: error\ndata: $errObj\n\n")
    }

    private suspend fun collectNonStreaming(
        reqId: String,
        channel: Channel<DeepSeekStreamEvent>,
        firstEvent: DeepSeekStreamEvent,
        clientFormat: ClientWireFormat,
        target: ModelTarget,
        requestedModel: String,
    ): AttemptResult {
        return try {
            val sink = DeepSeekWebSseRelay(requestedModel) {}
            if (firstEvent is DeepSeekStreamEvent.Line && !sink.onSseLine(firstEvent.line)) {
                sink.streamErrorMessage?.let { return AttemptResult.HttpError(502, it) }
            }
            while (true) {
                val ev = withTimeoutOrNull(90_000L) { channel.receiveCatching().getOrNull() } ?: break
                when (ev) {
                    is DeepSeekStreamEvent.Line -> {
                        if (!sink.onSseLine(ev.line)) {
                            sink.streamErrorMessage?.let { return AttemptResult.HttpError(502, it) }
                            break
                        }
                    }
                    is DeepSeekStreamEvent.Done -> break
                    is DeepSeekStreamEvent.Error -> {
                        val code = if (ev.isAuthError) 401 else 502
                        return AttemptResult.HttpError(code, ev.message)
                    }
                    is DeepSeekStreamEvent.Open -> Unit
                }
            }
            val blocks = buildJsonArray {
                val th = sink.collectedThinking.toString()
                if (th.isNotBlank()) {
                    add(buildJsonObject {
                        put("type", "thinking")
                        put("thinking", th)
                    })
                }
                add(buildJsonObject {
                    put("type", "text")
                    put("text", sink.collectedText.toString())
                })
            }
            val asAnthropic = buildJsonObject {
                put("id", "msg_${UUID.randomUUID().toString().take(16)}")
                put("type", "message")
                put("role", "assistant")
                put("model", requestedModel)
                put("content", blocks)
                put("stop_reason", "end_turn")
                put("stop_sequence", JsonNull)
                put("usage", buildJsonObject {
                    put("input_tokens", 0)
                    put("output_tokens", (sink.collectedText.length / 4).coerceAtLeast(1))
                })
            }
            val body = anthropicToClient(clientFormat, asAnthropic, requestedModel)
            AttemptResult.Success(
                ProxyDispatchResult.JsonSuccess(200, body, target.providerId, target.modelId)
            )
        } finally {
            cleanupRequest(reqId)
        }
    }

    private suspend fun ensureLoadedReady(): Boolean {
        val existingDeferred = withContext(Dispatchers.Main) {
            val wv = ensureWebViewOnMain()
            attachToHostIfAvailable(wv)
            val curUrl = wv.url.orEmpty()
            val curDef = pageReadyDeferred
            val readyOk = curUrl.contains("chat.deepseek.com") &&
                !curUrl.contains("sign_in") &&
                !curUrl.contains("login") &&
                curDef?.isCompleted == true &&
                pageReadyOk
            if (readyOk) {
                null
            } else if (curDef != null && !curDef.isCompleted && curUrl.contains("chat.deepseek.com")) {
                curDef
            } else {
                authReloadedOnce = false
                pageReadyOk = false
                CompletableDeferred<Boolean>().also {
                    pageReadyDeferred = it
                    wv.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                }
            }
        }
        if (existingDeferred == null) return true
        val ok = withTimeoutOrNull(20_000L) { existingDeferred.await() } == true
        if (!ok) {
            pageReadyOk = false
            if (pageReadyDeferred === existingDeferred && !existingDeferred.isCompleted) {
                existingDeferred.complete(false)
                pageReadyDeferred = null
            }
        }
        return ok
    }

    private fun attachToHostIfAvailable(wv: WebView) {
        val host = hostContainerRef?.get() ?: return
        if (wv.parent === host) return
        (wv.parent as? ViewGroup)?.let { prev ->
            runCatching { prev.removeView(wv) }
        }
        runCatching {
            host.addView(
                wv,
                FrameLayout.LayoutParams(1080, 1920),
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebViewOnMain(): WebView {
        bgWebView?.let { return it }
        val wv = WebView(context.applicationContext).apply {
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
            settings.userAgentString = settings.userAgentString
                .replace("; wv", "")
                .replace(Regex("""\s*Version/\d+(?:\.\d+)+"""), "")
            val wSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
            measure(wSpec, hSpec)
            layout(0, 0, 1080, 1920)
            onResume()
            resumeTimers()
            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onStreamOpen(reqId: String) {
                        activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Open)
                    }

                    @JavascriptInterface
                    fun onStreamLine(reqId: String, line: String) {
                        activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Line(line))
                    }

                    @JavascriptInterface
                    fun onStreamDone(reqId: String) {
                        activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Done)
                    }

                    @JavascriptInterface
                    fun onStreamError(reqId: String, message: String) {
                        val isAuth = message.startsWith(AUTH_ERR_PREFIX)
                        val clean = message.removePrefix(AUTH_ERR_PREFIX).trim()
                        logBuffer.warn("DeepSeek-Web", clean)
                        activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Error(clean, isAuth))
                    }

                    @JavascriptInterface
                    fun onDiag(reqId: String, message: String) {
                        logBuffer.info("DeepSeek-Web", "[$reqId] $message")
                    }
                },
                "FccDeepSeekBg",
            )
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    val msg = consoleMessage?.message().orEmpty()
                    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        logBuffer.warn("DeepSeek-JS", msg.take(240))
                    }
                    return false
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    runCatching { CookieManager.getInstance().flush() }
                    view?.evaluateJavascript(DEEPSEEK_BG_HOOK_JS, null)
                    val cur = url.orEmpty()
                    if (cur.contains("chat.deepseek.com")) {
                        if (cur.contains("sign_in") || cur.contains("login")) {
                            val token = configStore.current().deepseekWebToken
                            if (token.isNotBlank() && !authReloadedOnce && view != null) {
                                authReloadedOnce = true
                                val tokJs = JsonPrimitive(token).toString()
                                view.evaluateJavascript(
                                    "(function(){try{localStorage.setItem('userToken',JSON.stringify({value:$tokJs,__version:'0'}));return localStorage.getItem('userToken')!==null?'stored':'missing';}catch(e){return 'error:'+String(e);}})();",
                                ) { result ->
                                    if (result == "\"stored\"") {
                                        view.loadUrl(WebAccountAuthManager.DEEPSEEK_WEB_URL)
                                    } else {
                                        logBuffer.warn("DeepSeek-Web", "Não foi possível persistir a sessão no armazenamento do site.")
                                        pageReadyOk = false
                                        pageReadyDeferred?.complete(false)
                                    }
                                }
                                return
                            }
                            logBuffer.warn("DeepSeek-Web", "Redirecionado para login ($cur); sessão não autenticada.")
                            pageReadyOk = false
                            pageReadyDeferred?.complete(false)
                        } else {
                            pageReadyOk = true
                            pageReadyDeferred?.complete(true)
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString().orEmpty()
                        logBuffer.warn("DeepSeek-Web", "Erro ao carregar página: $desc")
                        pageReadyOk = false
                        pageReadyDeferred?.complete(false)
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    logBuffer.warn("DeepSeek-Web", "WebView renderer encerrado; recriando")
                    if (bgWebView === view) {
                        bgWebView = null
                    }
                    pageReadyOk = false
                    pageReadyDeferred?.complete(false)
                    pageReadyDeferred = null
                    runCatching {
                        (view?.parent as? ViewGroup)?.removeView(view)
                        view?.destroy()
                    }
                    return true
                }
            }
        }
        attachToHostIfAvailable(wv)
        bgWebView = wv
        return wv
    }

    private fun cleanupRequest(reqId: String) {
        activeStreams.remove(reqId)?.close()
        if (requestMutex.isLocked) {
            runCatching { requestMutex.unlock() }
        }
    }

    companion object {
        private const val AUTH_ERR_PREFIX = "__FCC_AUTH_ERR__:"

        private const val DEEPSEEK_BG_HOOK_JS = """
(function() {
  if (!window.__fccDsBgHooked) {
    window.__fccDsBgHooked = true;
    var origFetch = window.fetch;
    if (typeof origFetch === 'function') {
      window.fetch = function(input, init) {
        var url = typeof input === 'string' ? input : (input && input.url) || '';
        var requestReqId = window.__fccActiveReqId || window.__fccLastReqId;
        return origFetch.apply(this, arguments).then(function(resp) {
          if (url.indexOf('/api/v0/chat/completion') !== -1 ||
              url.indexOf('/api/v0/chat/continue') !== -1) {
            var reqId = requestReqId || window.__fccActiveReqId || window.__fccLastReqId;
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
            if (!reqId) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag('none', 'completion fetch sem reqId ativo (' + resp.status + ')');
              return resp;
            }
            window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'completion HTTP ' + resp.status);
            if (!resp.ok) {
              resp.clone().text().then(function(t) {
                var prefix = (resp.status === 401) ? '$AUTH_ERR_PREFIX' : '';
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, prefix + 'HTTP ' + resp.status + ': ' + (t || '').slice(0, 200));
              }).catch(function() {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'HTTP ' + resp.status);
              });
              return resp;
            }
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamOpen(reqId);
            try {
              var reader = resp.clone().body.getReader();
              var dec = new TextDecoder('utf-8');
              var buf = '';
              function pump() {
                return reader.read().then(function(res) {
                  if (res.done) {
                    if (buf.trim()) {
                      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, buf);
                    }
                    window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamDone(reqId);
                    return;
                  }
                  buf += dec.decode(res.value, { stream: true });
                  var lines = buf.split(/\r?\n/);
                  buf = lines.pop() || '';
                  for (var i = 0; i < lines.length; i++) {
                    if (lines[i].trim()) {
                      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lines[i]);
                    }
                  }
                  return pump();
                }).catch(function(err) {
                  window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(err && err.message || err || 'Stream error'));
                });
              }
              pump();
            } catch (e) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(e && e.message || e));
            }
          } else if (url.indexOf('/api/v0/chat/create_pow_challenge') !== -1 ||
                     url.indexOf('/api/v0/chat_session/create') !== -1) {
            var reqId2 = window.__fccActiveReqId || window.__fccLastReqId;
            if (!resp.ok) {
              window.__fccActiveReqId = null;
              var prefix2 = (resp.status === 401) ? '$AUTH_ERR_PREFIX' : '';
              if (reqId2) {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId2, prefix2 + 'Erro DeepSeek Web (HTTP ' + resp.status + ')');
              }
            } else if (reqId2) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId2, url.split('?')[0] + ' -> ' + resp.status);
            }
          }
          return resp;
        }).catch(function(err) {
          var reqId = requestReqId || window.__fccActiveReqId || window.__fccLastReqId;
          if (reqId && (url.indexOf('/api/v0/chat/completion') !== -1 ||
                        url.indexOf('/api/v0/chat/continue') !== -1 ||
                        url.indexOf('/api/v0/chat/create_pow_challenge') !== -1 ||
                        url.indexOf('/api/v0/chat_session/create') !== -1)) {
            window.__fccActiveReqId = null;
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'Falha de rede no WebView: ' + String(err && err.message || err));
          }
          throw err;
        });
      };
    }
  }

  if (!window.__fccDsXhrHooked && window.XMLHttpRequest) {
    window.__fccDsXhrHooked = true;
    var xhrOpen = XMLHttpRequest.prototype.open;
    var xhrSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(method, url) {
      this.__fccDsMethod = method;
      this.__fccDsUrl = String(url || '');
      return xhrOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      var xhr = this;
      var url = xhr.__fccDsUrl || '';
      var isCompletion = url.indexOf('/api/v0/chat/completion') !== -1 ||
                         url.indexOf('/api/v0/chat/continue') !== -1;
      var reqId = isCompletion ? (window.__fccActiveReqId || window.__fccLastReqId) : null;
      var lastIndex = 0;
      var lineBuffer = '';
      var opened = false;
      var finished = false;
      var failed = false;

      function fail(message, isAuth) {
        if (failed || finished) return;
        failed = true;
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(
          reqId,
          (isAuth ? '$AUTH_ERR_PREFIX' : '') + message
        );
        if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
      }

      function readAvailable(finalChunk) {
        if (failed || !reqId) return;
        try {
          if (xhr.responseType && xhr.responseType !== 'text') {
            fail('DeepSeek retornou XHR com responseType incompatível com SSE: ' + xhr.responseType, false);
            return;
          }
          var fullText = xhr.responseText || '';
          var newText = fullText.substring(lastIndex);
          lastIndex = fullText.length;
          lineBuffer += newText;
          var lines = lineBuffer.split(/\r?\n/);
          lineBuffer = lines.pop() || '';
          for (var i = 0; i < lines.length; i++) {
            if (lines[i].trim()) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lines[i]);
            }
          }
          if (finalChunk && lineBuffer.trim()) {
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lineBuffer);
            lineBuffer = '';
          }
        } catch (e) {
          fail('Falha lendo SSE via XHR: ' + String(e && e.message || e), false);
        }
      }

      if (isCompletion && reqId) {
        xhr.addEventListener('readystatechange', function() {
          if (failed || finished) return;
          if (xhr.readyState === 2 && !opened) {
            opened = true;
            if (xhr.status >= 200 && xhr.status < 300) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'completion XHR HTTP ' + xhr.status);
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamOpen(reqId);
            } else {
              var body = '';
              try { body = xhr.responseText || ''; } catch (e) {}
              fail('DeepSeek Web (XHR HTTP ' + xhr.status + '): ' + body.slice(0, 200), xhr.status === 401);
              return;
            }
          }
          if (xhr.readyState === 3 || xhr.readyState === 4) {
            readAvailable(xhr.readyState === 4);
          }
          if (xhr.readyState === 4 && !failed && !finished) {
            finished = true;
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamDone(reqId);
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
          }
        });
        xhr.addEventListener('error', function() {
          fail('Falha de rede na requisição SSE via XHR.', false);
        });
        xhr.addEventListener('abort', function() {
          fail('Requisição SSE via XHR foi cancelada.', false);
        });
        xhr.addEventListener('timeout', function() {
          fail('Tempo esgotado na requisição SSE via XHR.', false);
        });
      } else if (isCompletion) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag('none', 'completion XHR sem reqId ativo');
      }
      return xhrSend.apply(xhr, arguments);
    };
  }

  window.__fccSendPrompt = function(reqId, promptText, thinkingEnabled, cfgToken) {
    try {
      var rawToken = '';
      try {
        rawToken = localStorage.getItem('userToken') || '';
        if (!rawToken && cfgToken) {
          localStorage.setItem('userToken', JSON.stringify({ value: cfgToken, __version: '0' }));
          rawToken = localStorage.getItem('userToken') || '';
        }
      } catch (e) {}
      if (!rawToken) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Conta DeepSeek Web desconectada. Faça login novamente.');
        return;
      }
      if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
        return;
      }

      function clickNewChatIfInSession() {
        if (location.pathname && location.pathname.indexOf('/a/chat/s/') !== -1) {
          var homeLink = document.querySelector('a[href="/"]');
          if (homeLink) {
            homeLink.click();
            return true;
          }
          var btns = document.querySelectorAll('button, a, [role="button"]');
          for (var i = 0; i < btns.length; i++) {
            var b = btns[i];
            var label = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.innerText || '')).toLowerCase();
            if (label.indexOf('new chat') !== -1 || label.indexOf('novo chat') !== -1 ||
                label.indexOf('nova conversa') !== -1 || label.indexOf('新对话') !== -1 ||
                label.indexOf('开启新对话') !== -1) {
              b.click();
              return true;
            }
          }
        }
        return false;
      }

      function findComposerTextarea() {
        var list = document.querySelectorAll('textarea');
        for (var i = 0; i < list.length; i++) {
          var el = list[i];
          if (el.disabled) continue;
          var r = el.getBoundingClientRect();
          if (r.width > 0 && r.height > 0) return el;
        }
        return list.length > 0 && !list[0].disabled ? list[0] : null;
      }

      function findComposerBox(ta) {
        var node = ta.parentElement;
        for (var d = 0; d < 6 && node; d++) {
          var btns = node.querySelectorAll('button, [role="button"]');
          if (btns.length >= 2) return node;
          node = node.parentElement;
        }
        return ta.parentElement || document.body;
      }

      function isDisabledBtn(b) {
        return !!(b.disabled || b.getAttribute('aria-disabled') === 'true' || b.getAttribute('data-disabled') === 'true');
      }

      function findSendButton(ta) {
        var all = document.querySelectorAll('button, [role="button"]');
        for (var k = all.length - 1; k >= 0; k--) {
          var b = all[k];
          var meta = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '')).toLowerCase();
          if (meta.indexOf('send') !== -1 || meta.indexOf('enviar') !== -1 || meta.indexOf('发送') !== -1) {
            return b;
          }
        }
        var box = findComposerBox(ta);
        var candidates = box.querySelectorAll('button, [role="button"]');
        var taRect = ta.getBoundingClientRect();
        var best = null;
        var bestRight = -1;
        for (var i = candidates.length - 1; i >= 0; i--) {
          var c = candidates[i];
          var rect = c.getBoundingClientRect();
          if (rect.width <= 0 || rect.height <= 0) continue;
          var txt = ((c.innerText || '') + ' ' + (c.getAttribute('aria-label') || '') + ' ' + (c.getAttribute('title') || '')).toLowerCase();
          if (txt.indexOf('deepthink') !== -1 || txt.indexOf('r1') !== -1 ||
              txt.indexOf('pensamento') !== -1 || txt.indexOf('think') !== -1 ||
              txt.indexOf('search') !== -1 || txt.indexOf('pesquisa') !== -1 ||
              txt.indexOf('联网') !== -1 || txt.indexOf('深度思考') !== -1 ||
              txt.indexOf('attach') !== -1 || txt.indexOf('anex') !== -1 ||
              txt.indexOf('upload') !== -1 || txt.indexOf('file') !== -1 ||
              txt.indexOf('stop') !== -1 || txt.indexOf('parar') !== -1) {
            continue;
          }
          if (!c.querySelector('svg')) continue;
          if (rect.bottom >= taRect.top - 12 && !isDisabledBtn(c)) {
            if (rect.right >= bestRight) {
              bestRight = rect.right;
              best = c;
            }
          }
        }
        if (best) return best;
        // Fallback: last SVG button inside composer even if aria-disabled check didn't settle
        for (var j = candidates.length - 1; j >= 0; j--) {
          var fc = candidates[j];
          var ftxt = ((fc.innerText || '') + ' ' + (fc.getAttribute('aria-label') || '')).toLowerCase();
          if (ftxt.indexOf('deepthink') !== -1 || ftxt.indexOf('r1') !== -1 ||
              ftxt.indexOf('search') !== -1 || ftxt.indexOf('pesquisa') !== -1 ||
              ftxt.indexOf('attach') !== -1 || ftxt.indexOf('anex') !== -1) continue;
          if (fc.querySelector('svg')) return fc;
        }
        return null;
      }

      var clickedNewChat = clickNewChatIfInSession();
      var attempts = 0;
      var poll = setInterval(function() {
        attempts++;
        if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
          clearInterval(poll);
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
          return;
        }
        if (clickedNewChat && attempts <= 6 && location.pathname && location.pathname.indexOf('/a/chat/s/') !== -1) {
          return;
        }
        var ta = findComposerTextarea();
        if (ta) {
          clearInterval(poll);
          try {
            var scopeBox = findComposerBox(ta);
            var btns = scopeBox.querySelectorAll('button, [role="button"]');
            for (var i = 0; i < btns.length; i++) {
              var b = btns[i];
              var txt = ((b.innerText || '') + ' ' + (b.getAttribute('aria-label') || '')).toLowerCase();
              if (txt.indexOf('deepthink') !== -1 || txt.indexOf('r1') !== -1 || txt.indexOf('pensamento') !== -1 || txt.indexOf('深度思考') !== -1) {
                var cls = (b.className || '').toString().toLowerCase();
                var isActive = b.getAttribute('aria-pressed') === 'true' ||
                               b.getAttribute('data-selected') === 'true' ||
                               cls.indexOf('selected') !== -1 ||
                               cls.indexOf('active') !== -1 ||
                               cls.indexOf('checked') !== -1;
                if (isActive !== !!thinkingEnabled) {
                  b.click();
                }
                break;
              }
            }
          } catch (e) {}

          try {
            var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
            var prevVal = ta.value;
            setter.call(ta, promptText);
            if (ta._valueTracker) {
              ta._valueTracker.setValue(prevVal === promptText ? '' : prevVal);
            }
            try {
              ta.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText', data: promptText }));
            } catch (ie) {
              ta.dispatchEvent(new Event('input', { bubbles: true }));
            }
            ta.dispatchEvent(new Event('change', { bubbles: true }));
          } catch (e) {
            ta.value = promptText;
            ta.dispatchEvent(new Event('input', { bubbles: true }));
          }

          window.__fccActiveReqId = reqId;
          window.__fccLastReqId = reqId;
          window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'prompt preenchido em ' + location.pathname);
          setTimeout(function() {
            if (window.__fccActiveReqId === reqId) {
              window.__fccActiveReqId = null;
            }
          }, 25000);

          var sendTries = 0;
          var sendTimer = setInterval(function() {
            sendTries++;
            if (window.__fccActiveReqId !== reqId) {
              clearInterval(sendTimer);
              return;
            }
            var btn = findSendButton(ta);
            if (btn && !isDisabledBtn(btn)) {
              clearInterval(sendTimer);
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'clicando botao enviar');
              btn.click();
              return;
            }
            if (sendTries >= 12) {
              clearInterval(sendTimer);
              if (btn) {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'clicando botao enviar (fallback)');
                btn.click();
              } else {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'enviando via Enter fallback');
                ta.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                ta.dispatchEvent(new KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                ta.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
              }
            }
          }, 80);
          return;
        }
        if (attempts >= 32) {
          clearInterval(poll);
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'chat.deepseek.com não exibiu o campo de mensagem (' + location.pathname + ').');
        }
      }, 250);
    } catch (e) {
      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(e && e.message || e));
    }
  };
})();
"""
    }
}
