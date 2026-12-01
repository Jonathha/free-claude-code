package com.example.fcc

import android.content.Context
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
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.terminal.TerminalEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FccRuntime private constructor(appContext: Context) {
    private val context = appContext.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val logBuffer = ProxyLogBuffer()
    val configStore = SecureConfigStore(context)
    val chatHistoryStore = ChatHistoryStore(context)
    val assetExtractor = AssetExtractor(context).apply { ensureExtracted() }
    val providerClient = ProviderHttpClient(configStore, logBuffer)
    val webAuthManager = WebAccountAuthManager(configStore, providerClient, logBuffer)
    val shizukuManager = ShizukuManager(context, logBuffer).apply { register() }

    lateinit var proxyServer: FccProxyServer
        private set

    lateinit var adminController: AdminApiController
        private set

    lateinit var messagingManager: MessagingBotManager
        private set

    lateinit var terminalEngine: TerminalEngine
        private set

    init {
        providerClient.onBeforeOpenAiCodexAttempt = {
            webAuthManager.refreshOpenAiIfNeeded()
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
