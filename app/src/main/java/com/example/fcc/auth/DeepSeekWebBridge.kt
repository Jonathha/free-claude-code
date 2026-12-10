package com.example.fcc.auth

import android.content.Context
import android.view.ViewGroup
import android.webkit.WebView
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

class DeepSeekWebBridge(
    internal val context: Context,
    internal val configStore: SecureConfigStore,
    internal val logBuffer: ProxyLogBuffer,
) {
    internal val requestMutex = Mutex()
    internal val activeStreams = ConcurrentHashMap<String, Channel<DeepSeekStreamEvent>>()
    internal val submittedRequests = HashSet<String>()
    internal val nativeContinuations = ConcurrentHashMap<String, DeepSeekNativeContinuation>()

    @Volatile
    internal var bgWebView: WebView? = null

    @Volatile
    internal var hostContainerRef: WeakReference<ViewGroup>? = null

    // Main-thread only. The visible host owns the same WebView while the user is interacting.
    internal var verificationHost: ViewGroup? = null
    internal var verificationUnavailable: (() -> Unit)? = null

    @Volatile
    internal var pageReadyDeferred: CompletableDeferred<Boolean>? = null

    @Volatile
    internal var pageReadyOk: Boolean = false

    @Volatile
    internal var pageLoginRequired = false

    internal val chatSessions = DeepSeekWebChatSessions(
        disk = DeepSeekWebSessionDisk(File(context.filesDir, "deepseek_web_chat_sessions.bin"))
    )

    internal val messageLinks = DeepSeekWebMessageLinks(File(context.filesDir, "deepseek_web_message_links"))

    @Volatile
    internal var pendingTurn: DeepSeekWebPendingTurn? = null

    @Volatile
    internal var turnCompleted: Boolean = false

    fun attachHostContainer(host: ViewGroup) = attachHostContainerImpl(host)

    fun detachHostContainer(host: ViewGroup) = detachHostContainerImpl(host)

    fun warmUp() = warmUpImpl()

    internal suspend fun dispatch(
        clientFormat: ClientWireFormat,
        sourceAsAnthropic: JsonObject,
        target: ModelTarget,
        requestedModel: String,
        stream: Boolean,
    ): AttemptResult = dispatchImpl(clientFormat, sourceAsAnthropic, target, requestedModel, stream)

}
