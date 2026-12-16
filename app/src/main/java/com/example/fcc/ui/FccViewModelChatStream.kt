package com.example.fcc.ui

import android.app.Application
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentProgressSnapshot
import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_FAILURE
import com.example.fcc.auth.DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX
import com.example.fcc.auth.DeepSeekWebLocalRuns

open class FccViewModelChatStream(application: Application) : FccViewModelChatImages(application) {

    fun stopChatGeneration() {
        val remoteEditConfirmed = pendingChatEdit != null &&
            _chatMessages.value.lastOrNull { it.role == "user" }?.editScope?.let {
                DeepSeekWebLocalRuns.isEditConfirmed(it)
            } == true
        activeAssistantId = null
        _activeConversationId.value?.let { runtime.cancelConversationAgent(it) }
        chatJob?.cancel()
        chatJob = null
        val edit = pendingChatEdit
        if (edit != null && _activeConversationId.value == edit.conversationId) {
            pendingChatEdit = null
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
                    agentSteps = it.agentSteps.map { step ->
                        if (step.status == AgentStepStatus.RUNNING) step.copy(status = AgentStepStatus.ERROR, detail = "Interrompido") else step
                    },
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
        if (_activeConversationId.value != convId || activeAssistantId != id) return
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == id) transform(msg) else msg
        }
    }

    internal fun ChatUiMessage.withSnapshot(
        snap: AgentProgressSnapshot,
        streaming: Boolean = !snap.isFinished,
    ): ChatUiMessage {
        val error = snap.errorMessage
        val canKeepPartial = (snap.text.isNotBlank() && snap.text != error) || error == DEEPSEEK_TOOL_FORMAT_FAILURE ||
            error?.startsWith(DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX) == true
        val partial = if (snap.isError && canKeepPartial) {
            snap.text.ifBlank { text.takeIf { !isError || streamErrorDetail != null }.orEmpty() }
        } else ""
        val keepPriorCitations = snap.isError && partial != snap.text
        val sources = if (keepPriorCitations) {
            val knownIds = buildSet { snap.researchSources.forEach { add(it.id); addAll(it.alternateIds) } }
            snap.researchSources + researchSources.filter { it.id !in knownIds }
        } else snap.researchSources
        return copy(
            text = if (snap.isError) partial.ifBlank { error ?: text } else snap.text,
            streamErrorDetail = error?.takeIf { partial.isNotBlank() },
            thinking = snap.thinking,
            isStreaming = streaming,
            isError = snap.isError,
            agentSteps = snap.steps,
            previewArtifacts = snap.previewArtifacts,
            researchSources = sources,
            researchCitations = if (keepPriorCitations) researchCitations else snap.researchCitations,
            activePhase = snap.phase,
            activePhaseLabel = snap.phaseLabel,
        )
    }
}
