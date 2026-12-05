package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.components.cachedChatMarkdown
import com.example.fcc.ui.screens.AssistantTimelineItem
import com.example.fcc.ui.screens.buildAssistantTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

                val agent = withContext(Dispatchers.IO) { runtime.agentForConversation(convId) }
                val currentMessage = withContext(Dispatchers.IO) { buildApiMessageJson(userMsg, attachment?.base64Data) }
                val prefixes = withContext(Dispatchers.IO) {
                    chatHistoryPrefixSignature(historyBefore.dropLast(1)) to chatHistoryPrefixSignature(historyBefore + userMsg)
                }
                val activityRoot = java.io.File(getApplication<Application>().filesDir, "agent_workspaces/$convId/internal/activities")
                val finalSnap = agent.runConversationTurn(
                    currentMessage, historyBefore.lastOrNull()?.id, assistantId,
                    fallbackInitialMessages = {
                        buildList {
                            for (msg in historyBefore) {
                                if (msg.role == "assistant") addAll(restoreAgentAssistantHistory(msg, activityRoot))
                                else if (!msg.isError) add(buildApiMessageJson(msg, preloadedBase64 = null))
                            }
                            add(currentMessage)
                        }
                    },
                    previousPrefix = prefixes.first,
                    currentPrefix = prefixes.second,
                ) { snap ->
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
                if (chatJob === coroutineContext[Job]) {
                    _isChatStreaming.value = false
                    if (_activeConversationId.value == convId) {
                        persistActiveConversation(convId, _chatMessages.value)
                    }
                }
            }
        }
    }
}
