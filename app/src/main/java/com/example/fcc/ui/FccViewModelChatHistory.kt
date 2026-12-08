package com.example.fcc.ui

import android.app.Application

open class FccViewModelChatHistory(application: Application) : FccViewModelChatState(application) {

    init {
        loadChatHistory()
    }

    private fun loadChatHistory() {
        val snapshot = runtime.chatHistoryStore.load()
        _conversations.value = snapshot.conversations
        refreshSummaries()
        val activeId = snapshot.activeConversationId
            ?.takeIf { id -> snapshot.conversations.any { it.id == id } }
        if (activeId != null) {
            _activeConversationId.value = activeId
            val conv = snapshot.conversations.firstOrNull { it.id == activeId }
            _chatMessages.value = conv?.messages?.map { it.toUi() }.orEmpty()
        }
    }

    internal fun refreshSummaries() {
        _conversationSummaries.value = _conversations.value
            .sortedWith(compareByDescending<com.example.fcc.config.ChatConversationRecord> { it.isPinned }
                .thenByDescending { it.updatedAtMs })
            .map { conv ->
                ChatConversationSummary(
                    id = conv.id,
                    title = conv.title,
                    updatedAtMs = conv.updatedAtMs,
                    messageCount = conv.messages.size,
                    isPinned = conv.isPinned,
                )
            }
    }
}
