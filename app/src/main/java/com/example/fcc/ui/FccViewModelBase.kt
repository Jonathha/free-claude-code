package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.fcc.FccRuntime
import com.example.fcc.model.FccConfig
import com.example.fcc.messaging.BotRuntimeState
import com.example.fcc.proxy.ProxyLogEntry
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.terminal.TerminalSession
import com.example.fcc.auth.WebAuthState
import com.example.fcc.secrets.PendingSecretRequest
import com.example.fcc.secrets.SecretMeta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

open class FccViewModelBase(application: Application) : AndroidViewModel(application) {

    internal val runtime = FccRuntime.get(application)

    val config: StateFlow<FccConfig> = runtime.configStore.config
    val serverState: StateFlow<ProxyServerState> = runtime.proxyServer.state
    val shizukuStatus: StateFlow<ShizukuStatus> = runtime.shizukuManager.status
    val logs: StateFlow<List<ProxyLogEntry>> = runtime.logBuffer.logs
    val botState: StateFlow<BotRuntimeState> = runtime.messagingManager.state
    val terminalSessions: StateFlow<List<TerminalSession>> = runtime.terminalEngine.sessions
    val activeTerminalSessionId: StateFlow<String> = runtime.terminalEngine.activeSessionId
    val webAuthState: StateFlow<WebAuthState> = runtime.webAuthManager.authState
    val pendingSecretRequest: StateFlow<PendingSecretRequest?> = runtime.secretBroker.pending

    private val _savedSecretMetas = MutableStateFlow<List<SecretMeta>>(emptyList())
    val savedSecretMetas: StateFlow<List<SecretMeta>> = _savedSecretMetas.asStateFlow()

    init {
        refreshSavedSecrets()
    }

    fun refreshSavedSecrets() {
        _savedSecretMetas.value = runCatching { runtime.secretStore.metas() }.getOrDefault(emptyList())
    }

    fun submitSecretRequest(conversationId: String, requestId: String, values: Map<String, String>): Boolean {
        val saved = runtime.secretBroker.submit(conversationId, requestId, values)
        if (saved) refreshSavedSecrets()
        return saved
    }

    fun cancelSecretRequest(conversationId: String, requestId: String): Boolean =
        runtime.secretBroker.cancel(conversationId, requestId)

    fun deleteSavedSecret(name: String): Boolean {
        val removed = runCatching { runtime.secretStore.remove(name) }.getOrDefault(false)
        if (removed) refreshSavedSecrets()
        return removed
    }

    internal val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun dismissBanner() {
        _statusBanner.value = null
    }
}
