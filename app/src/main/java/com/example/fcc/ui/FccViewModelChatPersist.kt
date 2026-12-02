package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatHistorySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class FccViewModelChatPersist(application: Application) : FccViewModelChatHistory(application) {

    internal fun persistActiveConversation(
        convId: String,
        messages: List<ChatUiMessage>,
        suggestedTitle: String? = null,
    ) {
        val existingList = _conversations.value.toMutableList()
        val idx = existingList.indexOfFirst { it.id == convId }
        val now = System.currentTimeMillis()
        val derivedTitle = suggestedTitle?.takeIf { it.isNotBlank() }
            ?: existingList.getOrNull(idx)?.title
            ?: deriveConversationTitle(messages)

        val record = ChatConversationRecord(
            id = convId,
            title = derivedTitle,
            updatedAtMs = now,
            messages = messages.map { it.toRecord() },
        )
        if (idx >= 0) {
            existingList[idx] = record
        } else {
            existingList.add(0, record)
        }
        _conversations.value = existingList
        refreshSummaries()
        val snapshot = ChatHistorySnapshot(
            activeConversationId = _activeConversationId.value,
            conversations = existingList,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }
}
