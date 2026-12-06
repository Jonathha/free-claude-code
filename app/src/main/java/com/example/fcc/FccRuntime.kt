package com.example.fcc

import android.content.Context
import com.example.fcc.agent.AgentOrchestrator
import com.example.fcc.agent.AgentTerminalBridge
import com.example.fcc.memory.ProjectMemoryStore
import com.example.fcc.agent.LocalToolExecutor
import com.example.fcc.auth.WebAccountAuthManager
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.ChatHistoryStore
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.messaging.MessagingBotManager
import com.example.fcc.proxy.AdminApiController
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.service.ProxyServerService
import com.example.fcc.secrets.CredentialOperationGate
import com.example.fcc.secrets.EncryptedFileSecretStore
import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretRedactor
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.terminal.TerminalEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class FccRuntime private constructor(appContext: Context) {
    private val context = appContext.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val localAgentHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val logBuffer = ProxyLogBuffer()
    val configStore = SecureConfigStore(context)
    val chatHistoryStore = ChatHistoryStore(context)
    val assetExtractor = AssetExtractor(context).apply { ensureExtracted() }
    val providerClient = ProviderHttpClient(configStore, logBuffer)
    val webAuthManager = WebAccountAuthManager(configStore, providerClient, logBuffer)
    val deepSeekWebBridge = com.example.fcc.auth.DeepSeekWebBridge(context, configStore, logBuffer)
    val shizukuManager = ShizukuManager(context, logBuffer).apply { register() }
    val secretStore = EncryptedFileSecretStore(context)
    internal val credentialGate = CredentialOperationGate()
    val secretBroker = SecretBroker(secretStore)
    val secretInjector = SecretInjector(secretStore)
    val secretRedactor = SecretRedactor(secretStore)
    internal val projectMemory by lazy {
        ProjectMemoryStore(java.io.File(context.noBackupFilesDir, "fcc_project_memory.json")) { text ->
            secretRedactor.redact(text) != text
        }
    }

    lateinit var proxyServer: FccProxyServer
        private set

    lateinit var adminController: AdminApiController
        private set

    lateinit var messagingManager: MessagingBotManager
        private set

    lateinit var terminalEngine: TerminalEngine
        private set

    lateinit var agentTerminalBridge: AgentTerminalBridge
        private set

    lateinit var localToolExecutor: LocalToolExecutor
        private set

    lateinit var agentOrchestrator: AgentOrchestrator
        private set

    init {
        providerClient.onBeforeOpenAiCodexAttempt = {
            webAuthManager.refreshOpenAiIfNeeded()
        }
        providerClient.onDeepSeekWebDispatch = { clientFormat, sourceAsAnthropic, target, requestedModel, stream ->
            deepSeekWebBridge.dispatch(clientFormat, sourceAsAnthropic, target, requestedModel, stream)
        }
        adminController = AdminApiController(
            configStore = configStore,
            assetExtractor = assetExtractor,
            providerClient = providerClient,
            logBuffer = logBuffer,
            isServerRunning = { proxyServer.isRunning() },
        )
        proxyServer = FccProxyServer(
            configStore = configStore,
            providerClient = providerClient,
            adminController = adminController,
            logBuffer = logBuffer,
            onStopRequested = { ProxyServerService.stopService(context) },
        )
        messagingManager = MessagingBotManager(configStore, providerClient, logBuffer)
        terminalEngine = TerminalEngine(
            configStore = configStore,
            assetExtractor = assetExtractor,
            proxyServer = proxyServer,
            shizukuManager = shizukuManager,
            onStartServerService = { startServer() },
            onStopServerService = { stopServer() },
        )
        agentTerminalBridge = AgentTerminalBridge(
            context = context,
            configStore = configStore,
            assetExtractor = assetExtractor,
            proxyServer = proxyServer,
            shizukuManager = shizukuManager,
            logBuffer = logBuffer,
        )
        localToolExecutor = LocalToolExecutor(
            assetExtractor = assetExtractor,
            terminalBridge = agentTerminalBridge,
            secretBroker = secretBroker,
            secretInjector = secretInjector,
            secretRedactor = secretRedactor,
            credentialGate = credentialGate,
            projectMemory = projectMemory,
        )
        agentOrchestrator = AgentOrchestrator(
            terminalBridge = agentTerminalBridge,
            toolExecutor = localToolExecutor,
            logBuffer = logBuffer,
            configProvider = { configStore.current() },
            endpointUrlProvider = { "http://127.0.0.1:${configStore.current().port}/v1/messages" },
            httpClient = localAgentHttp,
        )
    }

    private val conversationAgents = mutableMapOf<String, AgentOrchestrator>()

    @Synchronized
    fun agentForConversation(id: String): AgentOrchestrator =
        conversationAgents.getOrPut(id) {
            createConversationAgent(id, context, localAgentHttp)
        }

    @Synchronized
    fun cancelConversationAgent(id: String) {
        conversationAgents[id]?.cancelActiveRun()
    }

    internal suspend fun deleteConversationAgent(id: String) {
        if (runCatching { java.util.UUID.fromString(id).toString() }.getOrNull() != id) return
        val agent = synchronized(this) { conversationAgents.remove(id) }
        agent?.cancelActiveRun()
        agent?.awaitIdle()
        val root = java.io.File(context.filesDir, "agent_workspaces").canonicalFile
        val session = java.io.File(root, id)
        if (!deleteAgentWorkspaceTree(session)) {
            logBuffer.warn("Agent", "Não foi possível remover completamente o workspace da conversa.")
        }
    }

    fun startServer() {
        proxyServer.start()
        ProxyServerService.startService(context)
        if (configStore.current().shizukuAutoManage && shizukuManager.refreshStatus() is ShizukuStatus.Ready) {
            scope.launch {
                shizukuManager.ensureForegroundServiceViaShizuku(ProxyServerService::class.java.name)
            }
        }
    }

    fun stopServer() {
        proxyServer.stop()
        ProxyServerService.stopService(context)
        if (configStore.current().shizukuAutoManage && shizukuManager.refreshStatus() is ShizukuStatus.Ready) {
            scope.launch {
                shizukuManager.stopForegroundServiceViaShizuku(ProxyServerService::class.java.name)
            }
        }
    }

    fun restartServer() {
        proxyServer.restart()
        ProxyServerService.restartService(context)
    }

    companion object {
        @Volatile
        private var instance: FccRuntime? = null

        fun init(context: Context): FccRuntime = get(context)

        fun get(context: Context): FccRuntime {
            return instance ?: synchronized(this) {
                instance ?: FccRuntime(context).also { instance = it }
            }
        }
    }
}
