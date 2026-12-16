package com.example.fcc.agent

import android.content.Context
import com.example.fcc.config.AssetExtractor
import java.io.File
import java.util.concurrent.atomic.AtomicReference

internal class AgentTerminalLocalProcess(
    private val context: Context,
    private val assetExtractor: AssetExtractor,
    private val workspaceDir: File,
    private val workspaceStateFile: File?,
) {
    private val activeProcess = AtomicReference<AgentManagedShell?>(null)

    fun cancelActiveExecution() {
        activeProcess.getAndSet(null)?.let { proc ->
            proc.stop()
        }
    }

    fun run(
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

            val streams = AgentTerminalProcessStreams(managed)
            readers = streams.readers
            readers.forEach { it.isDaemon = true; it.start() }

            readAgentTerminalProcessResult(managed, streams, workDir, timeoutMs)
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
}
