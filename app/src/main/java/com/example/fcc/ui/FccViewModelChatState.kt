package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.PreparedImageAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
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
    internal var pendingChatEdit: PendingChatEdit? = null

    // Escrita única e ordenada no armazenamento permanente, para todos os provedores.
    private val historyWriteQueue = Channel<ChatHistorySnapshot>(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (snapshot in historyWriteQueue) {
                runCatching { runtime.chatHistoryStore.save(snapshot) }.onFailure { error ->
                    runtime.logBuffer.warn("ChatHistory", "Falha ao salvar conversa: ${error.message}")
                }
            }
        }
    }

    internal fun saveChatSnapshot(snapshot: ChatHistorySnapshot) {
        historyWriteQueue.trySend(snapshot)
    }
}
