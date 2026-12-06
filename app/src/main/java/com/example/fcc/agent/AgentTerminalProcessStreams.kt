package com.example.fcc.agent

import com.example.fcc.terminal.BoundedProcessCapture
import java.io.File

internal class AgentTerminalProcessStreams(managed: AgentManagedShell) {
    val stdoutBuf = BoundedProcessCapture(AGENT_TERMINAL_MAX_OUTPUT_CHARS)
    val stderrBuf = BoundedProcessCapture(AGENT_TERMINAL_MAX_OUTPUT_CHARS)

    private val tOut = Thread {
        runCatching {
            managed.process.inputStream.bufferedReader().use { reader ->
                managed.readStartup(reader)
                stdoutBuf.drain(reader)
            }
        }
    }
    private val tErr = Thread {
        runCatching {
            managed.process.errorStream.bufferedReader().use(stderrBuf::drain)
        }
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
}
