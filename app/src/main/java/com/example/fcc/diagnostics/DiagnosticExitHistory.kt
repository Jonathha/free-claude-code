package com.example.fcc.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

internal fun recordPreviousExits(context: Context, root: File) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val manager = context.getSystemService(ActivityManager::class.java) ?: return
    val prefs = context.getSharedPreferences("diagnostic_exit_history", Context.MODE_PRIVATE)
    val last = prefs.getLong("last_timestamp", 0L)
    val exits = manager.getHistoricalProcessExitReasons(context.packageName, 0, 16)
        .filter { it.timestamp > last && it.pid != android.os.Process.myPid() }.sortedBy { it.timestamp }
    for (exit in exits) {
        val reason = when (exit.reason) {
            ApplicationExitInfo.REASON_CRASH -> "Crash Java"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "Crash nativo"
            ApplicationExitInfo.REASON_ANR -> "ANR (app sem resposta)"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "Encerrado por falta de memória"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Uso excessivo de recursos"
            ApplicationExitInfo.REASON_SIGNALED -> "Processo encerrado por sinal"
            else -> null
        }
        if (reason != null) {
            DiagnosticFiles.append(root, DiagnosticFiles.line("ERROR", "Android",
                reason + " | horário original: " + java.util.Date(exit.timestamp) +
                    " | status: " + exit.status + " | PSS KB: " + exit.pss), true)
        }
        if (!prefs.edit().putLong("last_timestamp", exit.timestamp).commit()) break
    }
}
