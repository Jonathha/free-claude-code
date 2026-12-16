package com.example.fcc

import android.content.Context
import com.example.fcc.agent.AgentOrchestrator
import com.example.fcc.agent.AgentTerminalBridge
import com.example.fcc.agent.LocalToolExecutor
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID

internal fun FccRuntime.createConversationAgent(
    id: String,
    context: Context,
    http: OkHttpClient,
): AgentOrchestrator {
    require(UUID.fromString(id).toString() == id)
    val session = File(File(context.filesDir, "agent_workspaces"), id)
    val bridge = AgentTerminalBridge(
        context, configStore, assetExtractor, proxyServer, shizukuManager, logBuffer,
        workspaceDir = File(session, "workspace"),
        workspaceStateFile = File(session, "internal/cwd"),
    )
    val executor = LocalToolExecutor(assetExtractor, bridge, secretBroker, secretInjector, secretRedactor, credentialGate, projectMemory)
    return AgentOrchestrator(
        terminalBridge = bridge,
        toolExecutor = executor,
        logBuffer = logBuffer,
        configProvider = { configStore.current() },
        endpointUrlProvider = { "http://127.0.0.1:${configStore.current().port}/v1/messages" },
        httpClient = http,
        transcriptStore = com.example.fcc.agent.AgentTranscriptStore(File(session, "internal/transcript.json"), secretRedactor),
    )
}
