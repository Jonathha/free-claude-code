package com.example.fcc.terminal

import okhttp3.Request

internal fun TerminalEngine.handleCurlCmd(sessionId: String, args: List<String>) {
        val url = args.lastOrNull { it.startsWith("http://") || it.startsWith("https://") }
        if (url == null) {
            appendLine(sessionId, "Usage: curl [-s] <http://127.0.0.1:8082/health>", TerminalLineKind.ERROR)
            return
        }
        val cfg = configStore.current()
        val reqBuilder = Request.Builder().url(url).get()
        if (url.contains("127.0.0.1") || url.contains("localhost")) {
            if (cfg.proxyAuthEnabled && cfg.proxyAuthToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${cfg.proxyAuthToken}")
            }
        }
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { r ->
                appendLine(sessionId, "HTTP ${r.code}\n${r.peekBody(16 * 1024L).string().take(4000)}")
            }
        }.onFailure { err ->
            appendLine(sessionId, "curl error: ${err.message}", TerminalLineKind.ERROR)
        }
    }
