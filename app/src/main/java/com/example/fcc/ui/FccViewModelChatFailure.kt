package com.example.fcc.ui

import android.app.Application
import com.example.fcc.agent.AgentPhase

open class FccViewModelChatFailure(application: Application) : FccViewModelChatStream(application) {

    internal fun applyChatFailure(convId: String, assistantId: String, e: Exception, canceled: Boolean) {
        if (activeAssistantId != assistantId || _activeConversationId.value != convId) return
        if (!canceled) com.example.fcc.diagnostics.DiagnosticLog.exception("Chat", e)
        updateAssistantMessage(convId, assistantId) { prev ->
            if (canceled) {
                prev.copy(
                    text = prev.text.ifBlank { "Geração interrompida." },
                    isStreaming = false,
                    activePhase = AgentPhase.CANCELLED,
                    activePhaseLabel = AgentPhase.CANCELLED.defaultLabel,
                )
            } else {
                prev.copy(
                    text = e.message ?: "Falha na conexão com o proxy local.",
                    isStreaming = false,
                    isError = true,
                    activePhase = AgentPhase.FAILED,
                    activePhaseLabel = AgentPhase.FAILED.defaultLabel,
                )
            }
        }
    }
}
