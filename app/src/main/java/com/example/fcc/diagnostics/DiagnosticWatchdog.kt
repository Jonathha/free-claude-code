package com.example.fcc.diagnostics

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal object DiagnosticWatchdog {
    private val main = Handler(Looper.getMainLooper())
    private val pending = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var foreground = false
    @Volatile private var sentAt = 0L
    private var reported = false
    private var shortStallReported = false
    private var lastShortStallAt: Long? = null

    init {
        scheduleCheck(1000)
    }

    private fun scheduleCheck(delayMs: Long) {
        worker.schedule(Runnable {
            runCatching { checkHeartbeat() }
            scheduleCheck(if (foreground) 100L else 1000L)
        }, delayMs, TimeUnit.MILLISECONDS)
    }

    fun foreground(active: Boolean) {
        if (active) sentAt = SystemClock.uptimeMillis()
        foreground = active
    }

    private fun checkHeartbeat() {
        if (!foreground) {
            reported = false
            shortStallReported = false
            return
        }
        val now = SystemClock.uptimeMillis()
        if (pending.compareAndSet(false, true)) {
            val recovered = reported || shortStallReported
            val elapsed = now - sentAt
            shortStallReported = false
            sentAt = now
            if (!main.post { pending.set(false) }) pending.set(false)
            if (recovered) {
                reported = false
                DiagnosticLog.record("INFO", "UI",
                    "Thread principal voltou a responder | intervalo observado ms=$elapsed | DiagnosticWatchdog.kt:checkHeartbeat")
            }
            return
        }
        val elapsed = now - sentAt
        if (!reported && elapsed >= 5000) {
            reported = true
            DiagnosticLog.stall("Possível travamento: " +
                elapsed + " ms | " + frameSummary(Looper.getMainLooper().thread.stackTrace))
        } else if (!shortStallReported && !reported && elapsed >= 100 &&
            (lastShortStallAt?.let { now - it >= 2000 } ?: true)) {
            val frames = Looper.getMainLooper().thread.stackTrace
            if (foreground && pending.get()) {
                shortStallReported = true
                lastShortStallAt = now
                DiagnosticLog.record("WARN", "UI", "Thread principal sem responder há " +
                    elapsed + " ms | " + frameSummary(frames))
            }
        }
    }
}
