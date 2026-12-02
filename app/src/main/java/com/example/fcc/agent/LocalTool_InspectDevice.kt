package com.example.fcc.agent

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun LocalToolExecutor.executeInspectDevice(): ToolExecutionResult {
        val snap = terminalBridge.probeCapabilities()
        val info = buildJsonObject {
            put("device_model", snap.deviceModel)
            put("android_sdk_int", snap.androidSdkInt)
            put("supported_abis", buildJsonArray {
                snap.supportedAbis.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("free_storage_mb", snap.freeSpaceMb)
            put("workspace_dir", snap.workspacePath)
            put("shizuku_status", snap.shizukuStatusLabel)
            put("shizuku_ready", snap.shizukuReady)
            if (snap.shizukuUid != null) put("shizuku_uid", snap.shizukuUid)
            put("local_proxy_running", snap.proxyRunning)
            put("local_proxy_url", "http://127.0.0.1:${snap.proxyPort}")
        }
        return ToolExecutionResult(
            ok = true,
            output = info.toString(),
            stepTitle = "Diagnóstico do dispositivo",
            stepDetail = "${snap.deviceModel} • Android SDK ${snap.androidSdkInt}",
        )
    }
