package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.components.cachedChatMarkdown
import com.example.fcc.ui.screens.AssistantTimelineItem
import com.example.fcc.ui.screens.buildAssistantTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class FccViewModelChatTurn(application: Application) : FccViewModelChatApiMessages(application) {

    internal fun launchAgentTurn(
        convId: String,
        assistantId: String,
        historyBefore: List<ChatUiMessage>,
        userMsg: ChatUiMessage,
        attachment: PreparedImageAttachment?,
    ) {
        chatJob = viewModelScope.launch {
            try {
                if (!runtime.proxyServer.isRunning()) {
                    runtime.startServer()
                    var waited = 0
                    while (!runtime.proxyServer.isRunning() && waited < 2500) {
                        delay(100)
                        waited += 100
                    }
                }

                val initialApiMessages = withContext(Dispatchers.IO) {
                    buildList {
                        for (msg in historyBefore) {
                            if (msg.isError || (msg.role == "assistant" && msg.text.isBlank() && msg.previewArtifacts.isEmpty())) continue
                            add(buildApiMessageJson(msg, preloadedBase64 = null))
                        }
                        add(buildApiMessageJson(userMsg, preloadedBase64 = attachment?.base64Data))
                    }
                }

                val agent = withContext(Dispatchers.IO) { runtime.agentForConversation(convId) }
                val finalSnap = agent.runConversationTurn(initialApiMessages, historyBefore.lastOrNull()?.id, assistantId) { snap ->
                    updateAssistantMessage(convId, assistantId) { prev -> prev.withSnapshot(snap) }
                }

                if (!finalSnap.isError) {
                    // Parseia o markdown final fora da main antes de encerrar o streaming (evita travada no último frame).
                    withContext(Dispatchers.Default) {
                        buildAssistantTimeline(finalSnap.text, finalSnap.steps).forEach { item ->
                            if (item is AssistantTimelineItem.Text) cachedChatMarkdown(item.text)
                        }
                    }
                }

                updateAssistantMessage(convId, assistantId) { prev ->
                    prev.withSnapshot(finalSnap, streaming = false)
                }
            } catch (e: Exception) {
                applyChatFailure(convId, assistantId, e)
            } finally {
                _isChatStreaming.value = false
                if (_activeConversationId.value == convId) {
                    persistActiveConversation(convId, _chatMessages.value)
                }
            }
        }
    }
}
