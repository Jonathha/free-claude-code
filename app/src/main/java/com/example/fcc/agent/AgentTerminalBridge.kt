package com.example.fcc.agent

import android.content.Context
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.shizuku.ShizukuManager
import java.io.File

/**
 * Hidden local Android terminal bridge dedicated to the AI agent.
 * Maintains working directory across commands, enforces safety policies,
 * probes real environment binaries, and routes to Shizuku only when actually authorized.
 */
class AgentTerminalBridge(
    context: Context,
    configStore: SecureConfigStore,
    assetExtractor: AssetExtractor,
    proxyServer: FccProxyServer,
    private val shizukuManager: ShizukuManager,
    private val logBuffer: ProxyLogBuffer,
    internal val workspaceDir: File = assetExtractor.workspaceDir,
    private val workspaceStateFile: File? = null,
) {
    internal val agentInternalDir: File? get() = workspaceStateFile?.parentFile

    private val directory = AgentTerminalWorkingDirectory(workspaceDir, workspaceStateFile)
    private val localProcess = AgentTerminalLocalProcess(context, assetExtractor, workspaceDir, workspaceStateFile)
    private val policy = AgentTerminalPolicy(context)
    private val binaryExecutionProof = AgentBinaryExecutionProof(context) { policy.secretVaultArtifactsPresent }
    private val capabilities = AgentTerminalCapabilities(
        context, configStore, assetExtractor, proxyServer, shizukuManager, workspaceDir, workspaceStateFile, directory,
    )

    internal val terminalAvailable: Boolean get() = !policy.secretVaultArtifactsPresent

    fun currentWorkingDirectory(): String = directory.currentWorkingDirectory()

    fun resetWorkingDirectory() = directory.resetWorkingDirectory()

    internal fun allowsWorkspacePath(file: File): Boolean = directory.allowsWorkspacePath(file)

    internal suspend fun verifyArm64BinaryExecution(): AgentBinaryExecutionProofResult =
        binaryExecutionProof.execute()

    fun cancelActiveExecution() = localProcess.cancelActiveExecution()

    suspend fun probeCapabilities(): AgentCapabilitiesSnapshot = capabilities.probeCapabilities()

    suspend fun executeCommand(
        command: String,
        cwdOverride: String? = null,
        useShizuku: Boolean = false,
        timeoutMs: Long = 15_000L,
    ): ShellExecutionOutput = executeAgentTerminalCommand(
        command, cwdOverride, useShizuku, timeoutMs, directory, policy, shizukuManager, logBuffer, localProcess,
    )

    fun isSensitivePath(file: File): Boolean = policy.isSensitivePath(file)

    companion object {}
}
