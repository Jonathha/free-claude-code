package com.example.fcc.agent

import android.content.Context
import android.os.Build
import android.os.StatFs
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File

internal class AgentTerminalCapabilities(
    private val context: Context,
    private val configStore: SecureConfigStore,
    private val assetExtractor: AssetExtractor,
    private val proxyServer: FccProxyServer,
    private val shizukuManager: ShizukuManager,
    private val workspaceDir: File,
    private val workspaceStateFile: File?,
    private val directory: AgentTerminalWorkingDirectory,
) {
    @Volatile
    private var cachedBinaries: List<String>? = null

    suspend fun probeCapabilities(): AgentCapabilitiesSnapshot = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        val shizuku = shizukuManager.refreshStatus()
        val shizukuReady = shizuku is ShizukuStatus.Ready
        val shizukuUid = (shizuku as? ShizukuStatus.Ready)?.uid
        val binaries = cachedBinaries ?: runInterruptible { detectAgentTerminalBinaries(workspaceDir, assetExtractor) }.also {
            if ("git" in it) cachedBinaries = it
        }

        val freeMb = runCatching {
            val stat = StatFs(workspaceDir.absolutePath)
            (stat.availableBytes / (1024L * 1024L))
        }.getOrDefault(0L)

        AgentCapabilitiesSnapshot(
            workspacePath = workspaceDir.absolutePath,
            filesDirPath = context.filesDir.absolutePath,
            currentWorkingDir = directory.currentWorkingDirectory(),
            shizukuStatusLabel = shizuku.label,
            shizukuReady = shizukuReady,
            shizukuUid = shizukuUid,
            availableBinaries = binaries,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidSdkInt = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            freeSpaceMb = freeMb,
            proxyRunning = proxyServer.isRunning(),
            proxyPort = cfg.port,
            activeModelRef = cfg.model,
            conversationScope = if (workspaceStateFile != null) workspaceDir.parentFile?.name else null,
        )
    }
}
