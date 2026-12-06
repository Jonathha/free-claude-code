package com.example.fcc.ui

import android.app.Application
import com.example.fcc.config.ChatHistorySnapshot

open class FccViewModelConversations(application: Application) : FccViewModelChatSend(application) {

    fun startNewChat() {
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
        if (_activeConversationId.value == conversationId) {
            refreshActiveDeepSeekHistory()
            return
        }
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

    fun clearChat() {
        startNewChat()
    }
}
