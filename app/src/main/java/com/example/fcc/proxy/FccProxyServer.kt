package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ProxyServerState {
    data object Stopped : ProxyServerState
    data class Starting(val host: String, val port: Int) : ProxyServerState
    data class Running(val host: String, val port: Int, val startedAtMs: Long) : ProxyServerState
    data class Error(val message: String) : ProxyServerState
}

class FccProxyServer(
    private val configStore: SecureConfigStore,
    val providerClient: ProviderHttpClient,
    val adminController: AdminApiController,
    private val logBuffer: ProxyLogBuffer,
    private val onStopRequested: () -> Unit = {},
) {
    private val _state = MutableStateFlow<ProxyServerState>(ProxyServerState.Stopped)
    val state: StateFlow<ProxyServerState> = _state.asStateFlow()

    private val lock = Any()
    private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    fun isRunning(): Boolean = _state.value is ProxyServerState.Running

    fun start(overridePort: Int? = null): Boolean {
        synchronized(lock) {
            if (engine != null && _state.value is ProxyServerState.Running) return true
            val cfg = configStore.current()
            val bindHost = "127.0.0.1"
            val bindPort = (overridePort ?: cfg.port).coerceIn(1024, 65535)
            _state.value = ProxyServerState.Starting(bindHost, bindPort)
            return try {
                val server = createFccProxyHttpServer(
                    bindHost, bindPort, configStore, providerClient, adminController, logBuffer, onStopRequested,
                )
                server.start(wait = false)
                engine = server
                _state.value = ProxyServerState.Running(bindHost, bindPort, System.currentTimeMillis())
                logBuffer.info("Server", "FCC Proxy started on http://$bindHost:$bindPort (auth=${cfg.proxyAuthEnabled})")
                true
            } catch (e: Throwable) {
                engine = null
                val msg = e.message ?: e.javaClass.simpleName
                _state.value = ProxyServerState.Error(msg)
                logBuffer.error("Server", "Failed to start proxy on $bindHost:$bindPort: $msg")
                false
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            val srv = engine
            engine = null
            runCatching { srv?.stop(300, 1000) }
            if (_state.value != ProxyServerState.Stopped) {
                _state.value = ProxyServerState.Stopped
                logBuffer.info("Server", "FCC Proxy stopped")
            }
        }
    }

    fun restart(): Boolean {
        stop()
        return start()
    }
}
