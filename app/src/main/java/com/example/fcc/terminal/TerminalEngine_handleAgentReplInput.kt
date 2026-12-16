package com.example.fcc.terminal

import kotlinx.coroutines.launch

import com.example.fcc.model.ReasoningPreference
internal fun TerminalEngine.handleAgentReplInput(sessionId: String, input: String) {
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val agent = session.activeAgent ?: return
        when {
            input == "/exit" || input == "/quit" || input == "exit" -> {
                updateSession(sessionId) { it.copy(activeAgent = null, agentModelOverride = null) }
                appendLine(sessionId, "Exited ${agent.command}. Local proxy server remains active.", TerminalLineKind.INFO)
            }
            input == "/clear" -> {
                updateSession(sessionId) { it.copy(agentConversation = emptyList()) }
                appendLine(sessionId, "Cleared conversation context.", TerminalLineKind.INFO)
            }
            input == "/status" -> {
                val cfg = configStore.current()
                val activeModel = session.agentModelOverride ?: cfg.model
                val route = cfg.resolveRoute(activeModel)
                appendLine(
                    sessionId,
                    "Agent: ${agent.displayName}\nProxy: http://127.0.0.1:${cfg.port} (${if (proxyServer.isRunning()) "RUNNING" else "STOPPED"})\nModel: $activeModel -> ${route.primary.fullRef} (effort=${route.primary.reasoning.wireValue})",
                    TerminalLineKind.INFO,
                )
            }
            input.startsWith("/model") -> {
                val arg = input.removePrefix("/model").trim()
                if (arg.isBlank()) {
                    val cur = session.agentModelOverride ?: configStore.current().model
                    appendLine(sessionId, "Current model: $cur\nUsage: /model <provider/model_id> or /model opus|sonnet|haiku|default", TerminalLineKind.INFO)
                } else {
                    if (!arg.equals("opus", true) && !arg.equals("sonnet", true) &&
                        !arg.equals("haiku", true) && !arg.equals("fable", true) &&
                        !arg.equals("default", true) && arg.contains("/")
                    ) {
                        configStore.update { it.copy(model = arg) }
                    }
                    updateSession(sessionId) { it.copy(agentModelOverride = arg) }
                    appendLine(sessionId, "Switched session model to: $arg (no restart required)", TerminalLineKind.INFO)
                }
            }
            input.startsWith("/effort") -> {
                val arg = input.removePrefix("/effort").trim()
                val pref = ReasoningPreference.fromWire(arg)
                if (arg.isBlank()) {
                    appendLine(sessionId, "Current effort: ${configStore.current().reasoningPolicy.wireValue}\nOptions: off, client, low, medium, high, max", TerminalLineKind.INFO)
                } else {
                    configStore.update { it.copy(reasoningPolicy = pref) }
                    appendLine(sessionId, "Reasoning effort set to: ${pref.wireValue}", TerminalLineKind.INFO)
                }
            }
            input == "/help" -> {
                appendLine(
                    sessionId,
                    "REPL Commands: /model <ref>, /effort <lvl>, /status, /clear, /exit\nAny other text is sent to ${agent.displayName} via http://127.0.0.1:${configStore.current().port}${agent.wireEndpoint}",
                    TerminalLineKind.INFO,
                )
            }
            else -> {
                scope.launch { dispatchAgentMessage(sessionId, agent, input) }
            }
        }
    }
