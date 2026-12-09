package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class FccViewModelChatHistory(application: Application) : FccViewModelChatState(application) {

    init {
        viewModelScope.launch { loadChatHistory() }
    }

    private suspend fun loadChatHistory() {
        val snapshot = try {
            withContext(Dispatchers.IO) { runtime.chatHistoryStore.load() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            historyLoadFailed = true
            runtime.logBuffer.warn("ChatHistory", "Falha ao carregar histórico: ${error.javaClass.simpleName}")
            requireChatHistoryReady()
            return
        }
        _conversations.value = snapshot.conversations
        refreshSummaries()
        val activeId = snapshot.activeConversationId
            ?.takeIf { id -> snapshot.conversations.any { it.id == id } }
        if (activeId != null) {
            _activeConversationId.value = activeId
            val conv = snapshot.conversations.firstOrNull { it.id == activeId }
            _chatMessages.value = conv?.messages?.map { it.toUi() }.orEmpty()
        }
        historyReady.value = true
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
