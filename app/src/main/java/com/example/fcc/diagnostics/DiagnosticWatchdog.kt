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

    init {
        worker.scheduleWithFixedDelay({ runCatching { checkHeartbeat() } }, 1, 1, TimeUnit.SECONDS)
    }

    fun foreground(active: Boolean) {
        if (active) sentAt = SystemClock.uptimeMillis()
        foreground = active
    }

    private fun checkHeartbeat() {
        if (!foreground) {
            reported = false
            return
        }
        val now = SystemClock.uptimeMillis()
        if (pending.compareAndSet(false, true)) {
            sentAt = now
            if (!main.post { pending.set(false) }) pending.set(false)
            if (reported) {
                reported = false
                DiagnosticLog.record("INFO", "UI", "Thread principal voltou a responder")
            }
        } else if (!reported && now - sentAt >= 5000) {
            reported = true
            DiagnosticLog.stall("Possível travamento: " +
                (now - sentAt) + " ms | " + frameSummary(Looper.getMainLooper().thread.stackTrace))
        }
    }
}
