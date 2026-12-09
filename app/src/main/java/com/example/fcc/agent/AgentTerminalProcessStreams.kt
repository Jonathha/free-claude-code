package com.example.fcc.agent

import com.example.fcc.terminal.BoundedProcessCapture
import java.io.File

internal class AgentTerminalProcessStreams(managed: AgentManagedShell) {
    val stdoutBuf = BoundedProcessCapture(AGENT_TERMINAL_MAX_OUTPUT_CHARS)
    val stderrBuf = BoundedProcessCapture(AGENT_TERMINAL_MAX_OUTPUT_CHARS)

    @Volatile private var stdoutComplete = false
    @Volatile private var stderrComplete = false
    val complete: Boolean get() = stdoutComplete && stderrComplete

    private val tOut = Thread {
        runCatching {
            managed.process.inputStream.bufferedReader().use { reader ->
                check(managed.readStartup(reader)) { "Inicialização do terminal não confirmada." }
                stdoutBuf.drain(reader)
            }
        }.onSuccess { stdoutComplete = true }
    }
    private val tErr = Thread {
        runCatching {
            managed.process.errorStream.bufferedReader().use(stderrBuf::drain)
        }.onSuccess { stderrComplete = true }
    }

    val readers = listOf(tOut, tErr)
}

internal fun readAgentTerminalProcessResult(
    managed: AgentManagedShell,
    streams: AgentTerminalProcessStreams,
    workDir: File,
    timeoutMs: Long,
): ShellExecutionOutput {
    val process = managed.process
    val (tOut, tErr) = streams.readers
    val stdoutBuf = streams.stdoutBuf
    val stderrBuf = streams.stderrBuf
    val finished = waitForAgentTerminalProcess(process, timeoutMs)
    return if (!finished) {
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
            outputComplete = streams.complete,
        )
    } else {
        tOut.join(800)
        tErr.join(800)
        val complete = streams.complete
        val stderr = stderrBuf.snapshot()
        ShellExecutionOutput(
            exitCode = process.exitValue(),
            stdout = stdoutBuf.snapshot(),
            stderr = if (complete) stderr else (stderr + "\n[Captura de saída incompleta; não presuma que stdout vazio significa ausência de dados.]").trim(),
            cwd = workDir.absolutePath,
            usedShizuku = false,
            uid = android.os.Process.myUid(),
            outputComplete = complete,
        )
    }
}
