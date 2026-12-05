package com.example.fcc.agent

import android.content.Context
import android.os.Build
import android.os.StatFs
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.terminal.BoundedProcessCapture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class ShellExecutionOutput(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val cwd: String,
    val usedShizuku: Boolean,
    val uid: Int?,
    val timedOut: Boolean = false,
    val blockedByPolicy: Boolean = false,
)

/**
 * Hidden local Android terminal bridge dedicated to the AI agent.
 * Maintains working directory across commands, enforces safety policies,
 * probes real environment binaries, and routes to Shizuku only when actually authorized.
 */
class AgentTerminalBridge(
    private val context: Context,
    private val configStore: SecureConfigStore,
    private val assetExtractor: AssetExtractor,
    private val proxyServer: FccProxyServer,
    private val shizukuManager: ShizukuManager,
    private val logBuffer: ProxyLogBuffer,
    internal val workspaceDir: File = assetExtractor.workspaceDir,
    private val workspaceStateFile: File? = null,
) {
    internal val agentInternalDir: File? get() = workspaceStateFile?.parentFile

    private val cwdRef = AtomicReference(restoreWorkspaceCwd(workspaceDir, workspaceStateFile))
    private val activeProcess = AtomicReference<AgentManagedShell?>(null)
    private val protectedSecretDirectory = context.noBackupFilesDir.absolutePath
        .trimEnd(File.separatorChar)
        .lowercase()
    private val secretVaultFile = File(context.noBackupFilesDir, "fcc_secret_vault.bin")
    private val secretVaultTemporaryFile = File(context.noBackupFilesDir, "fcc_secret_vault.bin.tmp")
    private val secretVaultArtifactsPresent: Boolean
        get() = secretVaultFile.exists() || secretVaultTemporaryFile.exists()
    private val binaryExecutionProof = AgentBinaryExecutionProof(context) { secretVaultArtifactsPresent }

    @Volatile
    private var cachedBinaries: List<String>? = null

    fun currentWorkingDirectory(): String {
        val cur = File(cwdRef.get())
        if (!cur.exists() || !cur.isDirectory || !allowsWorkspacePath(cur)) {
            workspaceDir.mkdirs()
            setWorkingDirectory(workspaceDir)
        }
        return cwdRef.get()
    }

    fun resetWorkingDirectory() {
        workspaceDir.mkdirs()
        setWorkingDirectory(workspaceDir)
    }

    internal fun allowsWorkspacePath(file: File): Boolean =
        workspaceStateFile == null || isWithinWorkspace(workspaceDir, file)

    private fun setWorkingDirectory(file: File) {
        cwdRef.set(file.absolutePath)
        persistWorkspaceCwd(workspaceStateFile, file)
    }

    internal suspend fun verifyArm64BinaryExecution(): AgentBinaryExecutionProofResult =
        binaryExecutionProof.execute()

    fun cancelActiveExecution() {
        activeProcess.getAndSet(null)?.let { proc ->
            proc.stop()
        }
    }

    suspend fun probeCapabilities(): AgentCapabilitiesSnapshot = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        val shizuku = shizukuManager.refreshStatus()
        val shizukuReady = shizuku is ShizukuStatus.Ready
        val shizukuUid = (shizuku as? ShizukuStatus.Ready)?.uid
        val binaries = cachedBinaries ?: detectAvailableBinaries().also {
            if ("git" in it) cachedBinaries = it
        }

        val freeMb = runCatching {
            val stat = StatFs(workspaceDir.absolutePath)
            (stat.availableBytes / (1024L * 1024L))
        }.getOrDefault(0L)

        AgentCapabilitiesSnapshot(
            workspacePath = workspaceDir.absolutePath,
            filesDirPath = context.filesDir.absolutePath,
            currentWorkingDir = currentWorkingDirectory(),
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

    suspend fun executeCommand(
        command: String,
        cwdOverride: String? = null,
        useShizuku: Boolean = false,
        timeoutMs: Long = 15_000L,
    ): ShellExecutionOutput = withContext(Dispatchers.IO) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) {
            return@withContext ShellExecutionOutput(
                exitCode = 2,
                stdout = "",
                stderr = "Comando vazio.",
                cwd = currentWorkingDirectory(),
                usedShizuku = false,
                uid = null,
            )
        }

        val policyViolation = checkCommandPolicy(trimmed)
        if (policyViolation != null) {
            logBuffer.warn("AgentTerminal", "Blocked command by safety policy: $policyViolation")
            return@withContext ShellExecutionOutput(
                exitCode = 126,
                stdout = "",
                stderr = policyViolation,
                cwd = currentWorkingDirectory(),
                usedShizuku = false,
                uid = null,
                blockedByPolicy = true,
            )
        }

        val targetDir = resolveWorkingDirectory(cwdOverride)
        if (targetDir == null) {
            return@withContext ShellExecutionOutput(
                exitCode = 1,
                stdout = "",
                stderr = "Diretório de trabalho inválido ou inacessível: ${cwdOverride ?: currentWorkingDirectory()}",
                cwd = currentWorkingDirectory(),
                usedShizuku = false,
                uid = null,
            )
        }

        // Pure directory change command
        val pureCd = parsePureCd(trimmed)
        if (pureCd != null) {
            val nextDir = resolveCandidateDir(targetDir, pureCd)
            return@withContext if (nextDir != null && nextDir.isDirectory && !isSensitivePath(nextDir) && allowsWorkspacePath(nextDir)) {
                setWorkingDirectory(nextDir)
                ShellExecutionOutput(
                    exitCode = 0,
                    stdout = nextDir.absolutePath,
                    stderr = "",
                    cwd = nextDir.absolutePath,
                    usedShizuku = false,
                    uid = null,
                )
            } else {
                ShellExecutionOutput(
                    exitCode = 1,
                    stdout = "",
                    stderr = "cd: diretório inexistente ou restrito: $pureCd",
                    cwd = targetDir.absolutePath,
                    usedShizuku = false,
                    uid = null,
                )
            }
        }

        val clampedTimeout = timeoutMs.coerceIn(1_000L, 600_000L)
        if (secretVaultArtifactsPresent) {
            return@withContext ShellExecutionOutput(
                exitCode = 126,
                stdout = "",
                stderr = "Terminal bloqueado enquanto existem credenciais no cofre: o processo local não é isolado do UID do app.",
                cwd = targetDir.absolutePath,
                usedShizuku = false,
                uid = null,
                blockedByPolicy = true,
            )
        }

        if (useShizuku) {
            val status = shizukuManager.refreshStatus()
            if (status !is ShizukuStatus.Ready) {
                return@withContext ShellExecutionOutput(
                    exitCode = 126,
                    stdout = "",
                    stderr = "Shizuku não está pronto no momento (${status.label}). Execute sem use_shizuku para usar o sandbox local ou peça ao usuário para autorizar o Shizuku.",
                    cwd = targetDir.absolutePath,
                    usedShizuku = false,
                    uid = null,
                )
            }
            val shizukuRes = shizukuManager.executeShell(
                command = trimmed,
                cwd = targetDir.absolutePath,
                timeoutMs = clampedTimeout,
            )
            return@withContext ShellExecutionOutput(
                exitCode = shizukuRes.exitCode,
                stdout = truncateOutput(shizukuRes.stdout),
                stderr = truncateOutput(shizukuRes.stderr),
                cwd = targetDir.absolutePath,
                usedShizuku = true,
                uid = shizukuRes.uid,
                timedOut = shizukuRes.exitCode == 124 && shizukuRes.stderr.contains("Timed out"),
            )
        }

        runInterruptible { runLocalSandboxProcess(trimmed, targetDir, clampedTimeout) }
    }

    private fun runLocalSandboxProcess(
        command: String,
        workDir: File,
        timeoutMs: Long,
    ): ShellExecutionOutput {
        var ownedProcess: AgentManagedShell? = null
        var readers = emptyList<Thread>()
        return try {
            val grouped = workspaceStateFile != null && AgentManagedShell.canGroup()
            val pb = ProcessBuilder(AgentManagedShell.arguments(command, grouped)).directory(workDir)
            assetExtractor.gitRuntime.configure(pb)
            val env = pb.environment()
            env["HOME"] = workspaceDir.absolutePath
            env["TMPDIR"] = if (workspaceStateFile == null) context.cacheDir.absolutePath
            else File(workspaceStateFile.parentFile, "tmp").apply { mkdirs() }.absolutePath
            env["FCC_WORKSPACE"] = workspaceDir.absolutePath

            val process = pb.start()
            val managed = AgentManagedShell(process, grouped)
            ownedProcess = managed
            activeProcess.set(managed)

            val stdoutBuf = BoundedProcessCapture(MAX_OUTPUT_CHARS)
            val stderrBuf = BoundedProcessCapture(MAX_OUTPUT_CHARS)

            val tOut = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { reader ->
                        managed.readStartup(reader)
                        stdoutBuf.drain(reader)
                    }
                }
            }
            val tErr = Thread {
                runCatching {
                    process.errorStream.bufferedReader().use(stderrBuf::drain)
                }
            }
            readers = listOf(tOut, tErr)
            readers.forEach { it.isDaemon = true; it.start() }

            val finished = waitForProcessCompat(process, timeoutMs)
            if (!finished) {
                managed.stop()
                tOut.join(400)
                tErr.join(400)
                ShellExecutionOutput(
                    exitCode = 124,
                    stdout = stdoutBuf.snapshot(),
                    stderr = (stderrBuf.snapshot() + "\n[Tempo limite excedido após ${timeoutMs}ms]").trim(),
                    cwd = workDir.absolutePath,
                    usedShizuku = false,
                    uid = android.os.Process.myUid(),
                    timedOut = true,
                )
            } else {
                tOut.join(800)
                tErr.join(800)
                ShellExecutionOutput(
                    exitCode = process.exitValue(),
                    stdout = stdoutBuf.snapshot(),
                    stderr = stderrBuf.snapshot(),
                    cwd = workDir.absolutePath,
                    usedShizuku = false,
                    uid = android.os.Process.myUid(),
                )
            }
        } catch (err: InterruptedException) {
            throw err
        } catch (err: Exception) {
            ShellExecutionOutput(
                exitCode = 1,
                stdout = "",
                stderr = err.message ?: err.javaClass.simpleName,
                cwd = workDir.absolutePath,
                usedShizuku = false,
                uid = null,
            )
        } finally {
            ownedProcess?.let { managed ->
                managed.stop()
                activeProcess.compareAndSet(managed, null)
                runCatching { managed.process.outputStream.close() }
                runCatching { managed.process.inputStream.close() }
                runCatching { managed.process.errorStream.close() }
            }
            readers.forEach { if (it.isAlive) it.interrupt() }
        }
    }

    private fun detectAvailableBinaries(): List<String> {
        val candidates = listOf(
            "sh", "ls", "cat", "grep", "find", "sed", "awk", "head", "tail", "wc",
            "mkdir", "cp", "mv", "touch", "chmod", "uname", "id", "df", "du", "ps",
            "toybox", "busybox", "getprop", "pm", "am", "dumpsys", "curl", "python3", "git",
        )
        return runCatching {
            val script = candidates.joinToString("; ") { bin ->
                "command -v $bin >/dev/null 2>&1 && echo $bin"
            }
            val proc = ProcessBuilder("sh", "-c", script)
                .directory(workspaceDir)
                .also { assetExtractor.gitRuntime.configure(it) }
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            waitForProcessCompat(proc, 3_000L)
            out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
        }.getOrElse { listOf("sh", "ls", "cat") }
    }

    private fun waitForProcessCompat(process: Process, timeoutMs: Long): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            try {
                process.exitValue()
                return true
            } catch (_: IllegalThreadStateException) {
                if (System.currentTimeMillis() >= deadline) return false
                Thread.sleep(25L)
            }
        }
    }

    fun isSensitivePath(file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }.lowercase()
        return path == protectedSecretDirectory ||
            path.startsWith("$protectedSecretDirectory/") ||
            path.contains("fcc_secret_vault") ||
            SENSITIVE_PATH_TOKENS.any { path.contains(it) }
    }

    private fun resolveWorkingDirectory(override: String?): File? {
        val base = File(currentWorkingDirectory())
        val resolved = if (override.isNullOrBlank()) base else resolveCandidateDir(base, override)
        if (resolved == null || !resolved.exists() || !resolved.isDirectory) return null
        if (isSensitivePath(resolved) || !allowsWorkspacePath(resolved)) return null
        return resolved
    }

    private fun resolveCandidateDir(base: File, rawPath: String): File? {
        val expanded = if (rawPath == "~" || rawPath.startsWith("~/")) {
            workspaceDir.absolutePath + rawPath.removePrefix("~")
        } else {
            rawPath
        }
        val f = if (expanded.startsWith("/")) File(expanded) else File(base, expanded)
        return runCatching { f.canonicalFile }.getOrNull()
    }

    private fun parsePureCd(command: String): String? {
        if (!command.startsWith("cd")) return null
        if (command == "cd") return workspaceDir.absolutePath
        if (!command.startsWith("cd ")) return null
        val arg = command.removePrefix("cd").trim()
        if (arg.contains("&&") || arg.contains(";") || arg.contains("|")) return null
        return arg.trim('"', '\'')
    }

    private fun checkCommandPolicy(cmd: String): String? {
        val lower = cmd.lowercase()
        for ((pattern, reason) in BLOCKED_COMMAND_PATTERNS) {
            if (pattern.containsMatchIn(lower)) {
                return "Operação bloqueada pela política de segurança local: $reason"
            }
        }
        if (
            lower.contains(protectedSecretDirectory) ||
            lower.contains(context.noBackupFilesDir.name.lowercase()) ||
            lower.contains("fcc_secret_vault") ||
            SENSITIVE_PATH_TOKENS.any { lower.contains(it) }
        ) {
            return "Acesso bloqueado: arquivos internos do cofre de credenciais não podem ser lidos ou alterados pelo agente."
        }
        return null
    }

    private fun truncateOutput(raw: String): String {
        val clean = raw.trimEnd()
        if (clean.length <= MAX_OUTPUT_CHARS) return clean
        return clean.take(MAX_OUTPUT_CHARS) + "\n... [saída truncada em $MAX_OUTPUT_CHARS caracteres]"
    }

    companion object {
        private const val MAX_OUTPUT_CHARS = 14_000
        private val SENSITIVE_PATH_TOKENS = emptyList<String>()
        private val BLOCKED_COMMAND_PATTERNS = emptyList<Pair<Regex, String>>()
    }
}
