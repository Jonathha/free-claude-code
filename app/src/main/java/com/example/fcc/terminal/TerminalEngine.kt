package com.example.fcc.terminal

import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class TerminalEngine(
    internal val configStore: SecureConfigStore,
    internal val assetExtractor: AssetExtractor,
    internal val proxyServer: FccProxyServer,
    internal val shizukuManager: ShizukuManager,
    internal val onStartServerService: () -> Unit,
    internal val onStopServerService: () -> Unit,
) {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal var lineCounter = 1L
    internal val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    internal val _sessions = MutableStateFlow(listOf(createInitialSession(1)))
    val sessions: StateFlow<List<TerminalSession>> = _sessions.asStateFlow()

    internal val _activeSessionId = MutableStateFlow(_sessions.value.first().id)
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    fun newSession() = newSessionImpl()

    fun selectSession(sessionId: String) = selectSessionImpl(sessionId)

    fun closeSession(sessionId: String) = closeSessionImpl(sessionId)

    fun clearActiveSession() = clearActiveSessionImpl()

    fun submitInput(rawInput: String) = submitInputImpl(rawInput)

    companion object {
        val AGENT_CLI_SPECS: Map<String, AgentCliSpec> = TERMINAL_AGENT_CLI_SPECS
        internal val HELP_TEXT: String = TERMINAL_HELP_TEXT
    }
}
