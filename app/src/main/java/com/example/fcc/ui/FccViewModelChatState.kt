package com.example.fcc.ui

import android.app.Application
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.PreparedImageAttachment
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

open class FccViewModelChatState(application: Application) : FccViewModelTerminal(application) {

    internal val _conversations = MutableStateFlow<List<ChatConversationRecord>>(emptyList())
    internal val _conversationSummaries = MutableStateFlow<List<ChatConversationSummary>>(emptyList())
    val conversations: StateFlow<List<ChatConversationSummary>> = _conversationSummaries.asStateFlow()

    internal val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    internal val _chatMessages = MutableStateFlow<List<ChatUiMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatUiMessage>> = _chatMessages.asStateFlow()

    internal val _pendingAttachment = MutableStateFlow<PreparedImageAttachment?>(null)
    val pendingAttachment: StateFlow<PreparedImageAttachment?> = _pendingAttachment.asStateFlow()

    internal val _isPreparingImage = MutableStateFlow(false)
    val isPreparingImage: StateFlow<Boolean> = _isPreparingImage.asStateFlow()

    internal val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    internal var chatJob: Job? = null
}
