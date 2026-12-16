package com.example.fcc.ui

import android.app.Application
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ThemeMode

open class FccViewModelControls(application: Application) : FccViewModelProviders(application) {

    fun startServer() {
        runtime.startServer()
    }

    fun stopServer() {
        runtime.stopServer()
    }

    fun restartServer() {
        runtime.restartServer()
    }

    fun refreshShizuku() {
        runtime.shizukuManager.refreshStatus()
    }

    fun requestShizukuPermission() {
        val ok = runtime.shizukuManager.requestPermission()
        if (!ok) {
            _statusBanner.value = "Shizuku ainda não está ativo. Ative via ADB ou abra o app Shizuku."
        }
    }

    fun openShizukuApp(): Boolean = runtime.shizukuManager.openShizukuApp()

    fun startMessagingBot() {
        runtime.messagingManager.startIfConfigured()
    }

    fun stopMessagingBot() {
        runtime.messagingManager.stop()
    }

    fun setThemeMode(mode: ThemeMode) {
        runtime.configStore.update { it.copy(themeMode = mode) }
    }

    internal fun saveAgentCustomization(value: String): Boolean = runCatching {
        val customization = value.take(FccConfig.AGENT_CUSTOMIZATION_MAX_CHARS)
        runtime.configStore.update { it.copy(agentCustomization = customization) }
    }.isSuccess

    fun clearLogs() {
        runtime.logBuffer.clear()
    }

    fun readAssetText(relPath: String): String =
        runtime.assetExtractor.readAssetText(relPath).orEmpty()
}
