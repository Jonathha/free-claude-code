package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal class AgentOrchestratorEngine(
    val terminalBridge: AgentTerminalBridge,
    val toolExecutor: LocalToolExecutor,
    val logBuffer: ProxyLogBuffer,
    val configProvider: () -> FccConfig,
    val endpointUrlProvider: () -> String,
    val httpClient: OkHttpClient,
    val maxAgentTurns: Int,
    val maxEstimatedContextTokens: Int,
) {
    val runMutex = kotlinx.coroutines.sync.Mutex()
    val activeCallRef = AtomicReference<Call?>(null)
    val cancelledFlag = AtomicBoolean(false)

    fun cancelActiveRun() {
        cancelledFlag.set(true)
        activeCallRef.getAndSet(null)?.let { call ->
            runCatching { call.cancel() }
        }
        terminalBridge.cancelActiveExecution()
    }

    suspend fun runTurn(
        initialMessages: List<JsonObject>,
        onProgress: (AgentProgressSnapshot) -> Unit,
    ): AgentProgressSnapshot = runAgentTurn(initialMessages, onProgress)
}
