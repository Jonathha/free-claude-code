package com.example.fcc.ui

import android.app.Application
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentProgressSnapshot
import com.example.fcc.auth.DeepSeekWebLocalRuns

open class FccViewModelChatStream(application: Application) : FccViewModelChatImages(application) {

    fun stopChatGeneration() {
        val remoteEditConfirmed = pendingChatEdit != null &&
            _chatMessages.value.lastOrNull { it.role == "user" }?.editScope?.let {
                DeepSeekWebLocalRuns.isEditConfirmed(it)
            } == true
        _activeConversationId.value?.let { runtime.cancelConversationAgent(it) }
        chatJob?.cancel()
        val edit = pendingChatEdit
        if (edit != null && _activeConversationId.value == edit.conversationId) {
            pendingChatEdit = null
            chatJob = null
            if (!remoteEditConfirmed) {
                _chatMessages.value = edit.originalMessages
                _isChatStreaming.value = false
                return
            }
        }
        _isChatStreaming.value = false
        val finalized = _chatMessages.value.map {
            if (it.isStreaming) {
                it.copy(
                    isStreaming = false,
                    text = it.text.ifBlank { "Geração interrompida." },
                    activePhase = AgentPhase.CANCELLED,
                    activePhaseLabel = AgentPhase.CANCELLED.defaultLabel,
                )
            } else {
                it
            }
        }
        _chatMessages.value = finalized
        _activeConversationId.value?.let { convId ->
            persistActiveConversation(convId, finalized)
        }
    }

    internal fun updateAssistantMessage(
        convId: String,
        id: String,
        transform: (ChatUiMessage) -> ChatUiMessage,
    ) {
        if (_activeConversationId.value != convId) return
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == id) transform(msg) else msg
        }
    }

    internal fun ChatUiMessage.withSnapshot(
        snap: AgentProgressSnapshot,
        streaming: Boolean = !snap.isFinished,
    ): ChatUiMessage = copy(
        text = if (snap.isError) (snap.errorMessage ?: text) else snap.text,
        thinking = snap.thinking,
        isStreaming = streaming,
        isError = snap.isError,
        agentSteps = snap.steps,
        previewArtifacts = snap.previewArtifacts,
        activePhase = snap.phase,
        activePhaseLabel = snap.phaseLabel,
    )
}
