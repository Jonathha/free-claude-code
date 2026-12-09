package com.example.fcc.ui

import androidx.lifecycle.viewModelScope
import com.example.fcc.agent.ResearchCitation
import com.example.fcc.agent.parseResearchCitations
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebMessageLink
import com.example.fcc.auth.deepSeekHistoryPublicText
import com.example.fcc.auth.deepSeekMemoryEpoch
import com.example.fcc.auth.deepSeekHistorySuffix
import com.example.fcc.auth.deepSeekWebPromptHash
import com.example.fcc.auth.deepSeekWebTurns
import com.example.fcc.auth.deepSeekWebSystemKey
import com.example.fcc.auth.readDeepSeekHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID

internal fun FccViewModelChatTurn.refreshActiveDeepSeekHistory() {
    val convId = _activeConversationId.value ?: return
    val token = config.value.deepseekWebToken
    if (_isChatStreaming.value || token.isBlank() || deepSeekHistoryJob?.isActive == true) return
    val previous = _chatMessages.value
    val oldJob = deepSeekHistoryJob
    deepSeekHistoryJob = viewModelScope.launch {
        oldJob?.join()
        val merged = readMergedDeepSeekHistory(convId, previous, token) ?: return@launch
        if (_activeConversationId.value == convId && !_isChatStreaming.value &&
            _chatMessages.value == previous && config.value.deepseekWebToken == token) {
            _chatMessages.value = merged
            persistActiveConversation(convId, merged)
        }
    }
}

internal suspend fun FccViewModelChatTurn.syncDeepSeekBeforeSend(
    convId: String, previous: List<ChatUiMessage>, userId: String, assistantId: String,
): List<ChatUiMessage> {
    if (!config.value.model.startsWith("deepseek_web/") || previous.isEmpty()) return previous
    val token = config.value.deepseekWebToken
    if (token.isBlank()) return previous
    deepSeekHistoryJob?.cancelAndJoin()
    val merged = readMergedDeepSeekHistory(convId, previous, token) ?: return previous
    val current = _chatMessages.value
    if (config.value.deepseekWebToken != token || _activeConversationId.value != convId || current.size != previous.size + 2 ||
        current.take(previous.size) != previous || current[previous.size].id != userId ||
        current.lastOrNull()?.id != assistantId) return previous
    val next = merged + current.takeLast(2)
    _chatMessages.value = next
    persistActiveConversation(convId, next)
    return merged
}

private suspend fun FccViewModelChatTurn.readMergedDeepSeekHistory(
    convId: String, previous: List<ChatUiMessage>, token: String,
): List<ChatUiMessage>? = withContext(Dispatchers.IO) {
    val answer = previous.lastOrNull()?.takeIf {
        it.role == "assistant" && !it.isStreaming && !it.isError && it.text.isNotBlank()
    } ?: return@withContext null
    val user = previous.getOrNull(previous.size - 2)?.takeIf {
        it.role == "user" && it.imagePath == null
    } ?: return@withContext null
    if (token.isBlank() || config.value.deepseekWebToken != token) return@withContext null
    val account = DeepSeekWebFingerprint.sha256Hex(token)
    val bridge = runtime.deepSeekWebBridge
    val link = bridge.messageLinks.find(convId, user.id)?.takeIf {
        it.accountKey == account && it.userTextHash == DeepSeekWebFingerprint.sha256Hex(user.text.trim())
    } ?: return@withContext null
    if (answer.modelLabel != link.modelId) return@withContext null
    val scope = previous.lastOrNull { it.editScope != null }?.editScope ?: convId
    val epoch = runCatching { runtime.projectMemory.epoch() }.getOrNull() ?: return@withContext null
    if (!bridge.requestMutex.tryLock()) return@withContext null
    try {
        val latest = bridge.chatSessions.latest(scope, link.modelId, account)
        if (latest != null && (latest.chatId != link.chatId || deepSeekMemoryEpoch(latest.systemKey) != epoch)) return@withContext null
        val branch = runtime.webAuthManager.readDeepSeekHistory(link.chatId, token) ?: return@withContext null
        currentCoroutineContext().ensureActive()
        fun localId(remoteId: Long) =
            UUID.nameUUIDFromBytes("$convId:$account:${link.chatId}:$remoteId".toByteArray(Charsets.UTF_8)).toString()
        val userRemoteId = branch.firstOrNull { localId(it.id) == user.id }?.id
        val answerRemoteId = branch.firstOrNull { localId(it.id) == answer.id }?.id
        if ((userRemoteId == null) != (answerRemoteId == null)) return@withContext null
        val anchorIds = if (userRemoteId != null && answerRemoteId != null) userRemoteId to answerRemoteId else null
        val suffix = deepSeekHistorySuffix(branch, link.promptHash, answer.text, anchorIds) ?: return@withContext null
        if (config.value.deepseekWebToken != token) return@withContext null
        val knownIds = buildSet { answer.researchSources.forEach { add(it.id); addAll(it.alternateIds) } }
        val remoteAnswer = branch.getOrNull(branch.size - suffix.size - 1)
        val parsed = remoteAnswer?.takeIf { knownIds.isNotEmpty() }?.let {
            parseResearchCitations(deepSeekHistoryPublicText(it.text), knownIds)
        }
        val restoredAnswer = if (parsed != null && parsed.text == answer.text && parsed.citations.isNotEmpty()) {
            val citations = (answer.researchCitations + parsed.citations).groupBy { it.offset }.toSortedMap()
                .map { (offset, items) -> ResearchCitation(offset, items.flatMap { it.sourceIds }.distinct().take(8)) }
            answer.copy(researchCitations = citations)
        } else answer
        val restoredPrevious = if (restoredAnswer == answer) previous else previous.dropLast(1) + restoredAnswer
        if (suffix.isEmpty()) return@withContext restoredPrevious.takeIf { it != previous }
        val additions = suffix.map { remote ->
            ChatUiMessage(
                id = localId(remote.id),
                role = remote.role,
                text = if (remote.role == "assistant") parseResearchCitations(remote.text).text else remote.text,
                modelLabel = if (remote.role == "assistant") link.modelId else "",
            )
        }
        val existing = previous.mapTo(HashSet()) { it.id }
        if (additions.any { it.id in existing }) return@withContext null
        val merged = restoredPrevious + additions
        val activityRoot = File(getApplication<android.app.Application>().filesDir, "agent_workspaces/$convId/internal/activities")
        fun requestFor(messages: List<ChatUiMessage>) = buildJsonObject {
            put("system", "## [IDENTIDADE E FLUXO DO AGENTE]\n[FCC_SESSION_SCOPE:$scope]")
            put("messages", JsonArray(buildList {
                for (message in messages) {
                    if (message.role == "assistant") addAll(restoreAgentAssistantHistory(message, activityRoot))
                    else if (!message.isError) add(buildApiMessageJson(message, preloadedBase64 = null))
                }
            }))
        }
        val prior = requestFor(previous)
        val priorHashes = DeepSeekWebFingerprint.chain(deepSeekWebSystemKey(prior, epoch), deepSeekWebTurns(prior))
        val entry = latest ?: priorHashes.asReversed().firstNotNullOfOrNull { hash ->
            bridge.chatSessions.exact(hash, link.modelId, account)?.takeIf { it.chatId == link.chatId }
        } ?: DeepSeekWebChatSessions.Entry(link.chatId, link.modelId, account)
        val request = requestFor(merged)
        val systemKey = deepSeekWebSystemKey(request, epoch)
        // Rebuilding the UI history cannot silently replace a compacted transcript.
        if (latest?.systemKey != null && latest.systemKey != systemKey) return@withContext null
        currentCoroutineContext().ensureActive()
        for (message in additions.filter { it.role == "user" }) {
            val saved = bridge.messageLinks.save(convId, message.id, DeepSeekWebMessageLink(
                link.chatId, link.modelId, account, deepSeekWebPromptHash(message.text),
                DeepSeekWebFingerprint.sha256Hex(message.text.trim()), false, 1,
            ))
            if (!saved) return@withContext null
        }
        val hashes = DeepSeekWebFingerprint.chain(systemKey, deepSeekWebTurns(request))
        if (!bridge.chatSessions.putConfirmed(scope, hashes.last(), entry.copy(systemKey = systemKey))) return@withContext null
        if (config.value.deepseekWebToken != token) return@withContext null
        merged
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        runtime.logBuffer.warn("DeepSeek-Web", "Não foi possível sincronizar o histórico; mensagens locais preservadas.")
        null
    } finally {
        bridge.requestMutex.unlock()
    }
}
