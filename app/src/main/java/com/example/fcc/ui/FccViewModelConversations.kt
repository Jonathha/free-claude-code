package com.example.fcc.ui

import android.app.Application
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.agent.normalizeConversationTitle

open class FccViewModelConversations(application: Application) : FccViewModelChatSend(application) {

    fun startNewChat() {
        if (!requireChatHistoryReady()) return
        deepSeekHistoryJob?.cancel()
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        _activeConversationId.value = null
        _chatMessages.value = emptyList()
        val snapshot = ChatHistorySnapshot(
            activeConversationId = null,
            conversations = _conversations.value,
        )
        saveChatSnapshot(snapshot)
    }

    fun selectConversation(conversationId: String) {
        if (!requireChatHistoryReady()) return
        if (_activeConversationId.value == conversationId) {
            refreshActiveDeepSeekHistory()
            return
        }
        if (_conversations.value.none { it.id == conversationId }) return
        deepSeekHistoryJob?.cancel()
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        val target = _conversations.value.firstOrNull { it.id == conversationId } ?: return
        _activeConversationId.value = target.id
        _chatMessages.value = target.messages.map { it.toUi() }
        val snapshot = ChatHistorySnapshot(
            activeConversationId = target.id,
            conversations = _conversations.value,
        )
        saveChatSnapshot(snapshot)
        refreshActiveDeepSeekHistory()
    }

    fun toggleConversationPin(conversationId: String) {
        if (!requireChatHistoryReady()) return
        updateConversationMetadata(conversationId) { it.copy(isPinned = !it.isPinned) }
    }

    fun renameConversation(conversationId: String, title: String) {
        if (!requireChatHistoryReady()) return
        val name = normalizeConversationTitle(title) ?: return
        updateConversationMetadata(conversationId) { it.copy(title = name, hasCustomTitle = true, titlePersonalizationPending = false) }
    }

    private fun updateConversationMetadata(
        conversationId: String, transform: (ChatConversationRecord) -> ChatConversationRecord,
    ) {
        val current = _conversations.value
        if (current.none { it.id == conversationId }) return
        val updated = current.map { if (it.id == conversationId) transform(it) else it }
        if (updated == current) return
        _conversations.value = updated
        refreshSummaries()
        saveChatSnapshot(ChatHistorySnapshot(_activeConversationId.value, updated))
    }

    fun clearChat() {
        startNewChat()
    }
}
