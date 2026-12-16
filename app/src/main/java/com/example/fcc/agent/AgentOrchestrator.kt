package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient

data class AgentProgressSnapshot(
    val text: String,
    val thinking: String,
    val phase: AgentPhase,
    val phaseLabel: String,
    val steps: List<AgentStepRecord>,
    val previewArtifacts: List<PreviewArtifactRecord>,
    val isFinished: Boolean = false,
    val isError: Boolean = false,
    val errorMessage: String? = null,
    val researchSources: List<ResearchSource> = emptyList(),
    val researchCitations: List<ResearchCitation> = emptyList(),
)

class AgentOrchestrator(
    terminalBridge: AgentTerminalBridge,
    toolExecutor: LocalToolExecutor,
    logBuffer: ProxyLogBuffer,
    configProvider: () -> FccConfig,
    endpointUrlProvider: () -> String,
    httpClient: OkHttpClient,
    maxAgentTurns: Int = 64,
    maxEstimatedContextTokens: Int = Int.MAX_VALUE,
    private val transcriptStore: AgentTranscriptStore? = null,
) {
    private val engine = AgentOrchestratorEngine(
        terminalBridge = terminalBridge,
        toolExecutor = toolExecutor,
        logBuffer = logBuffer,
        configProvider = configProvider,
        endpointUrlProvider = endpointUrlProvider,
        httpClient = httpClient,
        maxAgentTurns = maxAgentTurns,
        maxEstimatedContextTokens = maxEstimatedContextTokens,
    )

    fun cancelActiveRun() = engine.cancelActiveRun()

    internal suspend fun awaitIdle() = engine.runMutex.withLock { Unit }

    internal suspend fun runConversationTurn(
        currentMessage: JsonObject, previousAnchor: String?, anchor: String,
        fallbackInitialMessages: () -> List<JsonObject>,
        previousPrefix: String? = null,
        currentPrefix: String? = null,
        conversationScopeOverride: String? = null,
        onProgress: (AgentProgressSnapshot) -> Unit,
    ): AgentProgressSnapshot {
        val store = if (conversationScopeOverride == null) transcriptStore
            else transcriptStore?.forEditScope(conversationScopeOverride)
        return engine.runAgentTurn(
            listOf(currentMessage), onProgress, store, previousAnchor, anchor,
            fallbackInitialMessages, previousPrefix, currentPrefix, conversationScopeOverride,
        )
    }

    suspend fun runTurn(
        initialMessages: List<JsonObject>,
        onProgress: (AgentProgressSnapshot) -> Unit,
    ): AgentProgressSnapshot = engine.runTurn(initialMessages, onProgress)
}
