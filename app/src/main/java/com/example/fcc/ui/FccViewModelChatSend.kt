package com.example.fcc.ui

import android.app.Application
import com.example.fcc.agent.AgentPhase
import java.util.UUID

open class FccViewModelChatSend(application: Application) : FccViewModelChatTurn(application) {

    fun editChatMessage(messageId: String, rawPrompt: String): Boolean {
        if (!requireChatHistoryReady() || _isChatStreaming.value || _isPreparingImage.value || pendingChatEdit != null) return false
        val convId = _activeConversationId.value ?: return false
        val original = _chatMessages.value
        val plan = buildChatEditPlan(original, messageId, rawPrompt, UUID.randomUUID().toString()) ?: return false
        val assistant = ChatUiMessage(
            role = "assistant",
            text = "",
            modelLabel = config.value.model.substringAfter('/'),
            isStreaming = true,
            activePhase = AgentPhase.RECEIVING_REQUEST,
            activePhaseLabel = AgentPhase.RECEIVING_REQUEST.defaultLabel,
        )
        pendingChatEdit = PendingChatEdit(convId, assistant.id, original)
        _chatMessages.value = plan.prefix + plan.user + assistant
        _isChatStreaming.value = true
        launchAgentTurn(convId, assistant.id, plan.prefix, plan.user, null)
        return true
    }

    fun sendChatMessage(rawPrompt: String) {
        if (!requireChatHistoryReady() || _isPreparingImage.value) return
        val prompt = rawPrompt.trim()
        val attachment = _pendingAttachment.value
        if ((prompt.isEmpty() && attachment == null) || _isChatStreaming.value) return

        // Atomically consume pending attachment so double-tap or re-send cannot duplicate it
        _pendingAttachment.value = null

        val convId = _activeConversationId.value ?: UUID.randomUUID().toString().also {
            _activeConversationId.value = it
        }

        val cfg = config.value
        val activeModel = cfg.model
        val userMsg = ChatUiMessage(
            role = "user",
            text = prompt,
            imagePath = attachment?.localPath,
            imageMimeType = attachment?.mimeType,
        )
        val assistantId = UUID.randomUUID().toString()
        val placeholderAssistant = ChatUiMessage(
            id = assistantId,
            role = "assistant",
            text = "",
            modelLabel = activeModel.substringAfter('/'),
            isStreaming = true,
            activePhase = AgentPhase.RECEIVING_REQUEST,
            activePhaseLabel = AgentPhase.RECEIVING_REQUEST.defaultLabel,
        )

        val historyBefore = _chatMessages.value
        val nextMessages = _chatMessages.value + userMsg + placeholderAssistant
        _chatMessages.value = nextMessages
        _isChatStreaming.value = true

        val title = deriveConversationTitle(nextMessages)
        persistActiveConversation(convId, nextMessages, title)

        launchAgentTurn(convId, assistantId, historyBefore, userMsg, attachment)
    }
}
