package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.ChatHistorySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class FccViewModelConversations(application: Application) : FccViewModelChatSend(application) {

    fun startNewChat() {
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        _activeConversationId.value = null
        _chatMessages.value = emptyList()
        val snapshot = ChatHistorySnapshot(
            activeConversationId = null,
            conversations = _conversations.value,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        val target = _conversations.value.firstOrNull { it.id == conversationId } ?: return
        _activeConversationId.value = target.id
        _chatMessages.value = target.messages.map { it.toUi() }
        val snapshot = ChatHistorySnapshot(
            activeConversationId = target.id,
            conversations = _conversations.value,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    fun clearChat() {
        startNewChat()
    }
}
