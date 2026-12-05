package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.agent.AgentPhase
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
            var editSucceeded = false
            var editError: String? = null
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
                    conversationScopeOverride = editBranchScope(historyBefore, userMsg),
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
                editSucceeded = !finalSnap.isError && finalSnap.phase == AgentPhase.COMPLETED
                editError = finalSnap.errorMessage
            } catch (e: Exception) {
                editError = e.message
                applyChatFailure(convId, assistantId, e)
            } finally {
                if (chatJob === coroutineContext[Job]) {
                    val edit = pendingChatEdit?.takeIf { it.assistantId == assistantId && it.conversationId == convId }
                    if (edit != null) pendingChatEdit = null
                    if (_activeConversationId.value == convId) {
                        if (edit != null && !editSucceeded) {
                            _chatMessages.value = edit.originalMessages
                            _statusBanner.value = editError?.takeIf { it.isNotBlank() }
                                ?: "Não foi possível concluir a edição. A conversa original foi preservada."
                        } else {
                            persistActiveConversation(convId, _chatMessages.value)
                        }
                    }
                    _isChatStreaming.value = false
                }
            }
        }
    }
}
