package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.agent.AgentMemoryContext
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.ConversationTitleContext
import com.example.fcc.agent.hasExplicitConversationRenameRequest
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.auth.DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX
import com.example.fcc.auth.DEEPSEEK_UNCONFIRMED_SESSION_PREFIX
import com.example.fcc.auth.DeepSeekWebLocalRun
import com.example.fcc.auth.DeepSeekRecoveryTurn
import com.example.fcc.auth.DeepSeekWebLocalRuns
import com.example.fcc.auth.deepSeekWebUserText
import com.example.fcc.secrets.CredentialConversationContext
import com.example.fcc.ui.components.cachedChatMarkdown
import com.example.fcc.ui.screens.AssistantTimelineItem
import com.example.fcc.ui.screens.buildAssistantTimeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.EmptyCoroutineContext

open class FccViewModelChatTurn(application: Application) : FccViewModelChatApiMessages(application) {

    internal var deepSeekHistoryJob: Job? = null

    init {
        viewModelScope.launch {
            historyReady.first { it }
            refreshActiveDeepSeekHistory()
        }
    }

    private fun applyAgentConversationTitle(
        conversationId: String, assistantId: String, title: String, reason: String,
    ): Boolean {
        if (activeAssistantId != assistantId || _activeConversationId.value != conversationId || !_isChatStreaming.value ||
            _chatMessages.value.lastOrNull()?.id != assistantId) return false
        val current = _conversations.value
        val record = current.firstOrNull { it.id == conversationId } ?: return false
        if (record.hasCustomTitle && reason != "user_request") return false
        val pending = record.isTitlePersonalizationPending()
        if ((reason == "initial" && !pending) || (reason == "topic_change" && pending)) return false
        val updatedRecord = record.copy(
            title = title,
            hasCustomTitle = record.hasCustomTitle || reason == "user_request",
            titlePersonalizationPending = false,
        )
        if (updatedRecord == record) return true
        val updated = current.map { if (it.id == conversationId) updatedRecord else it }
        _conversations.value = updated
        refreshSummaries()
        saveChatSnapshot(ChatHistorySnapshot(_activeConversationId.value, updated))
        return true
    }

    internal fun launchAgentTurn(
        convId: String,
        assistantId: String,
        historyBefore: List<ChatUiMessage>,
        userMsg: ChatUiMessage,
        attachment: PreparedImageAttachment?,
    ) {
        chatJobsByConversation.values.forEach { jobs -> jobs.removeAll { it.isCompleted } }
        chatJobsByConversation.entries.removeAll { it.value.isEmpty() }
        val previousJobs = chatJobsByConversation[convId]?.toList().orEmpty()
        activeAssistantId = assistantId
        val job = viewModelScope.launch(CredentialConversationContext(convId, assistantId), start = CoroutineStart.LAZY) {
            var editSucceeded = false
            var editError: String? = null
            val scope = editBranchScope(historyBefore, userMsg) ?: convId
            var webRun: DeepSeekWebLocalRun? = null
            try {
                // Wait only for this conversation. Cancelled waiters cannot hide older jobs from future turns.
                previousJobs.joinAll()
                coroutineContext.ensureActive()
                val effectiveHistory = if (pendingChatEdit?.assistantId == assistantId) historyBefore
                    else syncDeepSeekBeforeSend(convId, historyBefore, userMsg.id, assistantId)
                // Editing an existing message keeps its remote session and must not switch to a memory-only session.
                val memoryEpoch = withContext(Dispatchers.IO) {
                    runCatching { runtime.projectMemory.epoch() }.getOrNull()
                }
                val memoryContext = if (pendingChatEdit?.assistantId == assistantId) null
                    else memoryEpoch?.let { AgentMemoryContext(convId, it) }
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
                val originalUser = pendingChatEdit?.takeIf { it.assistantId == assistantId }
                    ?.originalMessages?.firstOrNull { it.id == userMsg.id && it.role == "user" }
                val originalText = originalUser?.let { original ->
                    withContext(Dispatchers.IO) { deepSeekWebUserText(buildApiMessageJson(original, null)) }
                }
                val originalScope = originalUser?.let { editBranchScope(historyBefore, it) ?: convId }
                val legacyUnambiguous = originalUser != null &&
                    pendingChatEdit?.originalMessages?.count {
                        it.role == "user" && it.text.trim() == originalUser.text.trim()
                    } == 1
                val previousAnswer = effectiveHistory.lastOrNull()?.takeIf { it.role == "assistant" }
                val previousUser = effectiveHistory.getOrNull(effectiveHistory.size - 2)?.takeIf { it.role == "user" }
                val recoveryHistory = collectDeepSeekRecoveryHistory(effectiveHistory)
                val previousUnconfirmed = previousAnswer?.let(::isUnconfirmedDeepSeekAnswer) == true ||
                    recoveryHistory.any { it.unconfirmed }
                val localRun = DeepSeekWebLocalRun(
                    convId, userMsg.id, deepSeekWebUserText(currentMessage), originalText, originalScope,
                    legacyUnambiguous, previousUser?.id, previousUnconfirmed, memoryEpoch,
                    previousUser?.text?.trim(), previousAnswer?.takeUnless { it.isError || it.activePhase == AgentPhase.CANCELLED }?.text,
                    recoveryHistory = recoveryHistory,
                )
                webRun = localRun
                DeepSeekWebLocalRuns.register(scope, localRun)
                val prefixes = withContext(Dispatchers.IO) {
                    chatHistoryPrefixSignature(effectiveHistory.dropLast(1)) to chatHistoryPrefixSignature(effectiveHistory + userMsg)
                }
                val activityRoot = java.io.File(getApplication<Application>().filesDir, "agent_workspaces/$convId/internal/activities")
                val titleRecord = _conversations.value.firstOrNull { it.id == convId }
                val titleContext = ConversationTitleContext(
                    initial = titleRecord?.isTitlePersonalizationPending() ?: historyBefore.isEmpty(),
                    explicitRename = hasExplicitConversationRenameRequest(userMsg.text),
                    currentTitle = titleRecord?.title,
                    manualTitle = titleRecord?.hasCustomTitle == true,
                    automaticAllowed = pendingChatEdit?.assistantId != assistantId,
                ) { title, reason ->
                    withContext(Dispatchers.Main.immediate) {
                        applyAgentConversationTitle(convId, assistantId, title, reason)
                    }
                }
                val finalSnap = withContext((memoryContext ?: EmptyCoroutineContext) + titleContext) {
                    coroutineScope {
                        val snapshots = Channel<com.example.fcc.agent.AgentProgressSnapshot>(Channel.CONFLATED)
                        launch(Dispatchers.Main.immediate) {
                            for (snap in snapshots) {
                                updateAssistantMessage(convId, assistantId) { prev -> prev.withSnapshot(snap, streaming = true) }
                            }
                        }
                        try {
                            agent.runConversationTurn(
                                currentMessage, effectiveHistory.lastOrNull()?.id, assistantId,
                                fallbackInitialMessages = {
                                    buildList {
                                        for (msg in effectiveHistory) {
                                            if (msg.role == "assistant") addAll(restoreAgentAssistantHistory(msg, activityRoot))
                                            else if (!msg.isError) add(buildApiMessageJson(msg, preloadedBase64 = null))
                                        }
                                        add(currentMessage)
                                    }
                                },
                                previousPrefix = prefixes.first,
                                currentPrefix = prefixes.second,
                                conversationScopeOverride = editBranchScope(effectiveHistory, userMsg),
                            ) { snap -> snapshots.trySend(snap) }
                        } finally {
                            snapshots.close()
                        }
                    }
                }

                if (!finalSnap.isError) {
                    // Parseia o markdown final fora da main antes de encerrar o streaming (evita travada no último frame).
                    withContext(Dispatchers.Default) {
                        buildAssistantTimeline(finalSnap.text, finalSnap.steps, finalSnap.researchCitations).forEach { item ->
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
                applyChatFailure(convId, assistantId, e, e is CancellationException || coroutineContext[Job]?.isCancelled == true)
            } finally {
                webRun?.let { DeepSeekWebLocalRuns.unregister(scope, it) }
                val finishedJob = checkNotNull(coroutineContext[Job])
                chatJobsByConversation[convId]?.let { jobs ->
                    jobs.remove(finishedJob)
                    if (jobs.isEmpty()) chatJobsByConversation.remove(convId)
                }
                if (activeAssistantId == assistantId && chatJob === finishedJob) {
                    activeAssistantId = null
                    val edit = pendingChatEdit?.takeIf { it.assistantId == assistantId && it.conversationId == convId }
                    if (edit != null) pendingChatEdit = null
                    if (_activeConversationId.value == convId) {
                        if (edit != null && !editSucceeded && webRun?.remoteEditConfirmed != true) {
                            _chatMessages.value = edit.originalMessages
                            _statusBanner.value = editError?.takeIf { it.isNotBlank() }
                                ?: "Não foi possível concluir a edição. A conversa original foi preservada."
                        } else {
                            persistActiveConversation(convId, _chatMessages.value)
                        }
                    }
                    _isChatStreaming.value = false
                }
                if (chatJob === finishedJob) chatJob = null
            }
        }
        chatJobsByConversation.getOrPut(convId) { mutableSetOf() }.add(job)
        chatJob = job
        job.start()
    }
}

private fun isUnconfirmedDeepSeekAnswer(answer: ChatUiMessage): Boolean {
    if (!answer.isError && answer.activePhase != AgentPhase.CANCELLED) return false
    val detail = answer.streamErrorDetail ?: answer.text
    return detail.startsWith(DEEPSEEK_PARTIAL_OUTPUT_ERROR_PREFIX) ||
        detail.contains("Não foi possível confirmar a conclusão da resposta.") ||
        detail.contains(DEEPSEEK_UNCONFIRMED_SESSION_PREFIX) ||
        (answer.modelLabel.contains("deepseek", ignoreCase = true) &&
            (detail.contains("CHALLENGE_REQUIRED", ignoreCase = true) || answer.activePhase == AgentPhase.CANCELLED))
}

// Search past failed local-only attempts, but never cross a completed turn or an edit boundary.
internal fun collectDeepSeekRecoveryHistory(messages: List<ChatUiMessage>): List<DeepSeekRecoveryTurn> = buildList {
    var index = messages.lastIndex
    while (index >= 1) {
        val answer = messages[index]
        val user = messages[index - 1]
        if (answer.role != "assistant" || user.role != "user") break
        val completed = !answer.isError && !answer.isStreaming && answer.activePhase != AgentPhase.CANCELLED
        add(DeepSeekRecoveryTurn(user.id, user.text.trim(), answer.text.takeIf { completed },
            isUnconfirmedDeepSeekAnswer(answer)))
        if (completed || user.editScope != null) break
        index -= 2
    }
}
