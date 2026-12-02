package com.example.fcc.terminal

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun TerminalEngine.dispatchAgentMessage(sessionId: String, agent: AgentCliSpec, prompt: String) {
        updateSession(sessionId) { it.copy(isBusy = true) }
        try {
            if (!proxyServer.isRunning()) {
                appendLine(sessionId, "Proxy server is stopped; starting locally on port ${configStore.current().port}...", TerminalLineKind.INFO)
                onStartServerService()
                Thread.sleep(500)
            }
            val cfg = configStore.current()
            val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
            val modelRef = session.agentModelOverride ?: cfg.model
            val history = session.agentConversation + ("user" to prompt)

            val request = buildAgentRequest(
                agent = agent,
                port = cfg.port,
                modelRef = modelRef,
                history = history,
                proxyAuthEnabled = cfg.proxyAuthEnabled,
                proxyAuthToken = cfg.proxyAuthToken,
            )

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    appendLine(sessionId, "HTTP ${resp.code}: $raw", TerminalLineKind.ERROR)
                    return
                }
                val obj = WireTranslators.parseObject(raw)
                val text = if (agent.wireEndpoint == "/v1/responses") {
                    obj["output_text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                } else {
                    (obj["content"] as? JsonArray)
                        ?.mapNotNull { block ->
                            val b = block as? JsonObject ?: return@mapNotNull null
                            when (b["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                                "thinking" -> "[thinking]\n${b["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()}\n"
                                "text" -> b["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                                else -> null
                            }
                        }?.joinToString("\n")
                        .orEmpty()
                }.ifBlank { raw }

                appendLine(sessionId, text, TerminalLineKind.AGENT)
                updateSession(sessionId) { s ->
                    s.copy(agentConversation = (history + ("assistant" to text)).takeLast(24))
                }
            }
        } catch (e: Exception) {
            appendLine(sessionId, "Agent request failed: ${e.message}", TerminalLineKind.ERROR)
        } finally {
            updateSession(sessionId) { it.copy(isBusy = false) }
        }
    }
