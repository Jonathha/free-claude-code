package com.example.fcc.diagnostics

import android.content.Context
import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.FutureTask
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

internal object DiagnosticLog {
    @Volatile private var directory: File? = null
    private val dropped = AtomicInteger()
    private class LogWrite(val important: Boolean, val action: () -> Unit) : Runnable {
        override fun run() = action()
    }
    private val writer = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(128), { task, executor ->
            // Never evict a clear operation, or a pending important event for an INFO event.
            val replaceable = if ((task as? LogWrite)?.important == true)
                executor.queue.firstOrNull { it is LogWrite && !it.important } else null
            if (replaceable != null && executor.queue.remove(replaceable)) {
                dropped.incrementAndGet()
                if (!executor.queue.offer(task)) dropped.incrementAndGet()
            } else if (!executor.queue.offer(task)) dropped.incrementAndGet()
        })

    fun install(context: Context) {
        if (directory != null) return
        val root = File(context.filesDir, "diagnostics")
        directory = root
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                DiagnosticFiles.fatal(root, "CRASH", exceptionSummary(error))
            } catch (_: Throwable) {
                // Never replace the original exception or prevent Android handling it.
            } finally {
                if (previous != null) previous.uncaughtException(thread, error)
                else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
        }
        writer.execute {
            runCatching { DiagnosticFiles.pruneFatal(root) }
            runCatching { recordPreviousExits(context.applicationContext, root) }
        }
        record("INFO", "App", "Processo iniciado")
    }

    fun record(level: String, source: String, detail: String) {
        val root = directory ?: return
        val at = System.currentTimeMillis()
        val thread = if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) "main" else "worker"
        val boundedDetail = ("thread=$thread | " + detail.take(4000)).take(4096)
        writer.execute(LogWrite(level != "INFO") {
            runCatching {
                val lost = dropped.getAndSet(0)
                if (lost > 0) DiagnosticFiles.append(root, DiagnosticFiles.line("WARN", "Logs", "$lost evento(s) descartado(s) por saturação da fila."), true)
                DiagnosticFiles.append(root, DiagnosticFiles.line(level, source, boundedDetail, at), level != "INFO")
            }
        })
    }

    fun exception(source: String, error: Throwable) =
        record("ERROR", source, exceptionSummary(error))

    fun stall(detail: String) {
        directory?.let { root -> runCatching { DiagnosticFiles.fatal(root, "UI", detail) } }
    }

    fun snapshot(): List<String> = directory?.let { DiagnosticFiles.read(it) }.orEmpty()

    fun clear(): Boolean {
        val root = directory ?: return true
        val task = FutureTask<Boolean> {
            dropped.set(0)
            DiagnosticFiles.clear(root)
        }
        return try {
            writer.prestartCoreThread()
            writer.queue.put(task)
            task.get()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        } catch (_: Exception) {
            false
        }
    }

    fun proxyEvent(level: String, tag: String, message: String) {
        if (directory == null || level == "DEBUG") return
        runCatching {
            val category = diagnosticCategory(message, tag)
            if (level == "INFO" && category == null) return
            val source = tag.take(64).filter { it.isLetterOrDigit() || it in "_-." }
            val origin = if (level == "INFO") null else diagnosticOrigin(Thread.currentThread().stackTrace)
            record(level, source.ifBlank { "Proxy" },
                (category ?: "Aviso/falha registrada pelo componente") +
                    origin?.let { " | origem=$it" }.orEmpty())
        }
    }
}
