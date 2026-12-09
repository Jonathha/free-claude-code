package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.ChatHistorySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class FccViewModelConversationDelete(application: Application) : FccViewModelConversations(application) {

    fun deleteConversation(conversationId: String) {
        if (!requireChatHistoryReady()) return
        val pending = if (_activeConversationId.value == conversationId) chatJob else null
        if (_activeConversationId.value == conversationId && _isChatStreaming.value) {
            stopChatGeneration()
        }
        val removed = _conversations.value.firstOrNull { it.id == conversationId }
        val remaining = _conversations.value.filterNot { it.id == conversationId }
        _conversations.value = remaining
        refreshSummaries()

        if (_activeConversationId.value == conversationId) {
            deepSeekHistoryJob?.cancel()
            removePendingImage()
            val next = remaining.maxByOrNull { it.updatedAtMs }
            _activeConversationId.value = next?.id
            _chatMessages.value = next?.messages?.map { it.toUi() }.orEmpty()
        }

        val snapshot = ChatHistorySnapshot(
            activeConversationId = _activeConversationId.value,
            conversations = remaining,
        )
        saveChatSnapshot(snapshot)
        viewModelScope.launch(Dispatchers.IO) {
            pending?.join()
            if (removed != null) runtime.deleteConversationAgent(conversationId)
            removed?.messages?.forEach { msg ->
                runtime.chatHistoryStore.deleteImageFile(msg.imagePath)
            }
        }
    }
}
