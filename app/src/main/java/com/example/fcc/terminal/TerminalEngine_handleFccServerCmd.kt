package com.example.fcc.terminal

import com.example.fcc.proxy.ProxyServerState


internal fun TerminalEngine.handleFccServerCmd(sessionId: String, args: List<String>) {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        when (sub) {
            "start" -> {
                onStartServerService()
                appendLine(sessionId, "Requested proxy server start on http://127.0.0.1:${configStore.current().port}", TerminalLineKind.INFO)
            }
            "stop" -> {
                onStopServerService()
                appendLine(sessionId, "Requested proxy server stop.", TerminalLineKind.INFO)
            }
            "restart" -> {
                proxyServer.restart()
                appendLine(sessionId, "Proxy restarted on http://127.0.0.1:${configStore.current().port}", TerminalLineKind.INFO)
            }
            else -> {
                val st = proxyServer.state.value
                val text = when (st) {
                    is ProxyServerState.Running -> "RUNNING on http://${st.host}:${st.port}"
                    is ProxyServerState.Starting -> "STARTING on ${st.host}:${st.port}"
                    is ProxyServerState.Error -> "ERROR: ${st.message}"
                    ProxyServerState.Stopped -> "STOPPED"
                }
                appendLine(sessionId, "fcc-server status: $text", TerminalLineKind.INFO)
            }
        }
    }
