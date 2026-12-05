package com.example.fcc.shizuku

import android.content.Context
import android.os.Build
import android.os.Process
import androidx.annotation.Keep
import com.example.fcc.terminal.BoundedProcessCapture
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

@Serializable
data class ShizukuExecPayload(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val uid: Int,
)

class ShizukuShellUserService : IShizukuShellService.Stub {

    @Keep
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun exec(command: String, cwd: String?, timeoutMs: Long): String {
        val workDir = cwd?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isDirectory }
        val effectiveTimeout = timeoutMs.coerceIn(1_000L, 60_000L)
        var ownedProcess: java.lang.Process? = null
        var readers = emptyList<Thread>()
        return try {
            val pb = ProcessBuilder("sh", "-c", command)
            if (workDir != null) {
                pb.directory(workDir)
            }
            val process = pb.start()
            ownedProcess = process
            val stdoutBuf = BoundedProcessCapture(MAX_CAPTURE_CHARS)
            val stderrBuf = BoundedProcessCapture(MAX_CAPTURE_CHARS)

            val tOut = Thread {
                runCatching { process.inputStream.bufferedReader().use(stdoutBuf::drain) }
            }
            val tErr = Thread {
                runCatching { process.errorStream.bufferedReader().use(stderrBuf::drain) }
            }
            readers = listOf(tOut, tErr)
            readers.forEach { it.isDaemon = true; it.start() }

            val finished = waitForProcessCompat(process, effectiveTimeout)
            if (!finished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
                tOut.join(500)
                tErr.join(500)
                Json.encodeToString(
                    ShizukuExecPayload.serializer(),
                    ShizukuExecPayload(
                        exitCode = 124,
                        stdout = stdoutBuf.snapshot(),
                        stderr = (stderrBuf.snapshot() + "\n[Timed out after ${effectiveTimeout}ms]").trim(),
                        uid = Process.myUid(),
                    ),
                )
            } else {
                tOut.join(1000)
                tErr.join(1000)
                Json.encodeToString(
                    ShizukuExecPayload.serializer(),
                    ShizukuExecPayload(
                        exitCode = process.exitValue(),
                        stdout = stdoutBuf.snapshot(),
                        stderr = stderrBuf.snapshot().trimEnd(),
                        uid = Process.myUid(),
                    ),
                )
            }
        } catch (t: Throwable) {
            Json.encodeToString(
                ShizukuExecPayload.serializer(),
                ShizukuExecPayload(
                    exitCode = 1,
                    stdout = "",
                    stderr = t.message ?: t.javaClass.simpleName,
                    uid = Process.myUid(),
                ),
            )
        } finally {
            ownedProcess?.let { process ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.destroyForcibly()
                    else process.destroy()
                }
                runCatching { process.outputStream.close() }
                runCatching { process.inputStream.close() }
                runCatching { process.errorStream.close() }
            }
            readers.forEach { if (it.isAlive) it.interrupt() }
        }
    }

    private fun waitForProcessCompat(process: java.lang.Process, timeoutMs: Long): Boolean {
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

    companion object {
        private const val MAX_CAPTURE_CHARS = 64_000
    }
}
