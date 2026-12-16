package com.example.fcc.agent

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun LocalToolExecutor.executeCapabilities(): ToolExecutionResult {
        val snap = terminalBridge.probeCapabilities()
        val json = buildJsonObject {
            put("workspace_path", snap.workspacePath)
            put("current_working_dir", snap.currentWorkingDir)
            put("terminal_available", isAgentTerminalAvailable())
            terminalBridge.agentInternalDir?.let { put("terminal_tmp_dir", java.io.File(it, "tmp").absolutePath) }
            put("shizuku_ready", snap.shizukuReady)
            put("shizuku_status", snap.shizukuStatusLabel)
            if (snap.shizukuUid != null) put("shizuku_uid", snap.shizukuUid)
            put("available_binaries", buildJsonArray {
                snap.availableBinaries.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("device_model", snap.deviceModel)
            put("android_sdk", snap.androidSdkInt)
            put("free_space_mb", snap.freeSpaceMb)
            put("proxy_running", snap.proxyRunning)
            put("proxy_port", snap.proxyPort)
            put("active_model", snap.activeModelRef)
        }
        return ToolExecutionResult(
            ok = true,
            output = json.toString(),
            stepTitle = "Capacidades verificadas",
            stepDetail = if (snap.shizukuReady) "Shizuku ativo (uid ${snap.shizukuUid})" else snap.shizukuStatusLabel,
        )
    }
