package com.example.fcc.terminal

import com.example.fcc.model.ProviderCatalog


internal fun TerminalEngine.handleFccDoctorCmd(sessionId: String) {
        val cfg = configStore.current()
        val configuredProviders = ProviderCatalog.ALL.filter { it.isConfigured(cfg) }
        val shizuku = shizukuManager.refreshStatus()
        val adminHtmlExists = assetExtractor.readAssetText("admin_static/index.html") != null
        appendLine(
            sessionId,
            buildString {
                appendLine("=== fcc-doctor ===")
                appendLine("Proxy Server : ${if (proxyServer.isRunning()) "RUNNING" else "STOPPED"} (127.0.0.1:${cfg.port})")
                appendLine("Proxy Auth   : ${if (cfg.proxyAuthEnabled) "ENABLED" else "DISABLED"}")
                appendLine("Active Model : ${cfg.model}")
                appendLine("Fallbacks    : ${cfg.modelFallbacks.size}")
                appendLine("Providers OK : ${configuredProviders.size}/${ProviderCatalog.ALL.size} (${configuredProviders.joinToString { it.providerId }.ifBlank { "none" }})")
                appendLine("Shizuku      : ${shizuku.label}")
                appendLine("Admin Web UI : ${if (adminHtmlExists) "READY (/admin)" else "MISSING"}")
                appendLine("Workspace    : ${assetExtractor.workspaceDir.absolutePath}")
            }.trimEnd(),
            TerminalLineKind.INFO,
        )
    }
