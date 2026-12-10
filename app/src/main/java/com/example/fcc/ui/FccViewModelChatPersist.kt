package com.example.fcc.ui

import android.app.Application
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatHistorySnapshot

open class FccViewModelChatPersist(application: Application) : FccViewModelChatHistory(application) {

    internal fun persistActiveConversation(
        convId: String,
        messages: List<ChatUiMessage>,
        suggestedTitle: String? = null,
    ) {
        val existingList = _conversations.value.toMutableList()
        val idx = existingList.indexOfFirst { it.id == convId }
        val now = System.currentTimeMillis()
        val existing = existingList.getOrNull(idx)
        val derivedTitle = existing?.title
            ?: suggestedTitle?.takeIf { it.isNotBlank() }
            ?: deriveConversationTitle(messages)

        val record = ChatConversationRecord(
            id = convId,
            title = derivedTitle,
            updatedAtMs = now,
            messages = messages.map { it.toRecord() },
            isPinned = existing?.isPinned ?: false,
            hasCustomTitle = existing?.hasCustomTitle ?: false,
            titlePersonalizationPending = existing?.isTitlePersonalizationPending() ?: true,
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
        saveChatSnapshot(snapshot)
    }
}
