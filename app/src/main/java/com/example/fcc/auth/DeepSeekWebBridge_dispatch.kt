package com.example.fcc.auth

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT
import com.example.fcc.agent.isDeepSeekToolFormatRepair
import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import java.util.UUID

internal suspend fun DeepSeekWebBridge.dispatchImpl(
        clientFormat: ClientWireFormat,
        sourceAsAnthropic: JsonObject,
        target: ModelTarget,
        requestedModel: String,
        stream: Boolean,
    ): AttemptResult {
        if (configStore.current().deepseekWebToken.isBlank()) {
            return AttemptResult.HttpError(401, "Conta DeepSeek Web não conectada.")
        }
        requestMutex.lock()
        pendingTurn = null
        turnCompleted = false
        val reqId = UUID.randomUUID().toString().take(12)
        val channel = Channel<DeepSeekStreamEvent>(Channel.UNLIMITED)
        activeStreams[reqId] = channel

        fun conflict(reason: String, message: String): AttemptResult {
            com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "DeepSeek-Web",
                "HTTP 409 | motivo=$reason | requisição=$reqId | DeepSeekWebBridge_dispatch.kt:dispatchImpl")
            cleanupRequest(reqId)
            return AttemptResult.HttpError(409, message)
        }

        try {
            val cfg = configStore.current()
            if (cfg.deepseekWebToken.isBlank()) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(401, "Conta DeepSeek Web não conectada.")
            }
            val loaded = ensureLoadedReady()
            if (!loaded) {
                cleanupRequest(reqId)
                return deepSeekPageFailure("Não foi possível carregar chat.deepseek.com em segundo plano.")
            }
            val terminal = if (stream && clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES) {
                DeepSeekWebTerminal.forRequest(sourceAsAnthropic, reqId)
            } else {
                null
            }
            val deepThinkEnabled = target.reasoning.enablesDeepSeekWebDeepThink()
            val turns = deepSeekWebTurns(sourceAsAnthropic)
            val systemKey = deepSeekWebSystemKey(sourceAsAnthropic)
            val hashes = DeepSeekWebFingerprint.chain(systemKey, turns)
            val requestedInstructions = deepSeekAgentInstructionBlocks(sourceAsAnthropic)
            val hasCustomization = requestedInstructions.any(::isDeepSeekCustomizationBlock)
            val hasInvestigation = requestedInstructions.any(::isDeepSeekInvestigationBlock)
            val hasEffortGuide = requestedInstructions.any { it == com.example.fcc.agent.AGENT_EFFORT_GUIDE }
            val accountKey = DeepSeekWebFingerprint.sha256Hex(cfg.deepseekWebToken)
            val localRun = DeepSeekWebLocalRuns.find(sourceAsAnthropic)
            val scope = deepSeekWebConversationScope(sourceAsAnthropic)?.takeIf { localRun != null }
            val generation = deepSeekCompactionGeneration(sourceAsAnthropic)
            if (localRun?.unconfirmedSubmission == true) {
                return conflict("SUBMISSAO_NAO_CONFIRMADA", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX A última solicitação ainda não foi confirmada. Nenhuma chamada foi repetida nem um novo chat criado.")
            }
            val repairingToolFormat = isDeepSeekToolFormatRepair(sourceAsAnthropic)
            if (repairingToolFormat && (localRun?.firstRequestStarted != true || terminal == null ||
                (localRun.isEdit && !localRun.remoteEditConfirmed))) {
                return conflict("SESSAO_FERRAMENTA_INDISPONIVEL", "A sessão original da ferramenta não está disponível.")
            }
            val firstLocalRequest = localRun != null && !localRun.firstRequestStarted &&
                turns.lastOrNull() == ("user" to localRun.userText)
            if (localRun?.isEdit == true && !localRun.remoteEditConfirmed) {
                if (!firstLocalRequest || localRun.remoteEditAttempted) {
                    return conflict("EDICAO_NAO_CONFIRMADA", "Edição DeepSeek sem confirmação. Nenhuma nova conversa foi criada.")
                }
                val editTarget = resolveEditTarget(localRun, turns, target.modelId, accountKey)
                if (editTarget == null) {
                    return conflict("ALVO_EDICAO_NAO_CONFIRMADO", "Não foi possível associar com segurança a mensagem ao chat original do DeepSeek.")
                }
                if (editTarget.promptHash?.let(::isDeepSeekFilePrompt) == true) {
                    return conflict("EDICAO_ANEXO_NAO_CONFIRMADA", "A edição remota de mensagens enviadas como arquivo ainda não pode ser confirmada. A conversa original foi preservada.")
                }
                val original = localRun.originalScope?.let { chatSessions.latest(it, target.modelId, accountKey) }
                if (original?.systemKey != null && (deepSeekMemoryEpoch(original.systemKey) != (localRun.memoryEpoch ?: 0L) ||
                        ((localRun.memoryEpoch ?: 0L) > 0L && original.chatId != editTarget.chatId))) {
                    return conflict("EPOCA_MEMORIA_DIVERGENTE", "O contexto da memória foi removido. Não é possível reabrir a sessão antiga para edição.")
                }
                if (!openDeepSeekChat(editTarget.chatId) || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure("Não foi possível abrir a conversa original para edição.")
                }
                if (editTarget.freshCount > turns.size) {
                    return conflict("CONTEXTO_EDICAO_INDISPONIVEL", "O contexto original da mensagem não está disponível.")
                }
                val prior = chatSessions.find(hashes, turns, target.modelId, accountKey)
                    ?.takeIf { !editTarget.fullPrompt && it.chatId == editTarget.chatId }
                // Editing may remove the turn that delivered an instruction. Reinstall the
                // current guidance in the replacement instead of trusting the discarded suffix.
                val replacementPlan = when {
                    editTarget.fullPrompt -> DeepSeekFollowUpPlan(
                        buildDeepSeekWebPrompt(sourceAsAnthropic, terminal),
                        deepSeekInstructionHashes(sourceAsAnthropic, terminal),
                    )
                    editTarget.freshCount in 1..turns.size -> planDeepSeekWebFollowUp(
                        sourceAsAnthropic, turns.takeLast(editTarget.freshCount), terminal,
                        previousHashes = emptyMap(), clearCustomization = prior?.customizationApplied == true,
                    )
                    else -> null
                }
                val replacement = replacementPlan?.text
                localRun.firstRequestStarted = true
                localRun.remoteEditAttempted = true
                localRun.compactionGeneration = generation
                pendingTurn = DeepSeekWebPendingTurn(
                    hashes.last(), target.modelId, accountKey,
                    DeepSeekWebPendingLink(localRun, editTarget.fullPrompt, editTarget.freshCount, null),
                    investigationSeen = prior?.investigationSeen == true || (replacement != null && hasInvestigation),
                    customizationApplied = if (replacement != null) hasCustomization else prior?.customizationApplied == true,
                    effortGuideSeen = if (replacement != null) hasEffortGuide else prior?.effortGuideSeen == true,
                    localRun = localRun, systemKey = systemKey, expectedChatId = editTarget.chatId,
                    instructionHashes = replacementPlan?.instructionHashes.orEmpty(), scope = scope,
                )
                editDeepSeekPrompt(reqId, editTarget, localRun.userText, replacement, deepThinkEnabled)
                val firstEvent = withTimeoutOrNull(30_000L) { channel.receive() }
                return handleDeepSeekFirstEvent(
                    reqId, channel, firstEvent, clientFormat, target, requestedModel, stream, terminal,
                    localRun = localRun,
                )
            }

            val latest = scope?.let { chatSessions.latest(it, target.modelId, accountKey) }
            val observed = scope?.let { messageLinks.observed(it, target.modelId, accountKey) }
            val sameTarget = localRun?.confirmedModelId == target.modelId && localRun?.confirmedAccountKey == accountKey
            val confirmedKey = localRun?.confirmedRequestKey?.takeIf { sameTarget }
            val priorSystem = localRun?.confirmedSystemKey?.takeIf { sameTarget } ?: observed?.systemKey ?: latest?.systemKey
            val allowFresh = localRun != null && deepSeekMayStartNewGeneration(
                priorSystem, generation, localRun.authorizedCompactionGeneration, localRun.memoryEpoch,
            ) && (observed == null || (localRun.memoryEpoch ?: 0L) > deepSeekMemoryEpoch(observed.systemKey))
            var taken = if (allowFresh) null else chatSessions.find(hashes, turns, target.modelId, accountKey)
            val anchorKey = confirmedKey ?: latest?.confirmedKey
            val anchorChat = localRun?.confirmedChatId?.takeIf { sameTarget } ?: latest?.chatId
            val priorLink = localRun?.let { run ->
                run.previousUserMessageId?.let { messageLinks.find(run.conversationId, it) }
            }?.takeIf { it.modelId == target.modelId && it.accountKey == accountKey }
            val recoveryLinks = if (localRun != null && firstLocalRequest && !localRun.isEdit &&
                (observed != null || localRun.previousUnconfirmedDeepSeek)) {
                localRun.recoveryHistory.mapNotNull { previous ->
                    messageLinks.find(localRun.conversationId, previous.messageId)?.takeIf {
                        it.modelId == target.modelId && it.accountKey == accountKey &&
                            it.userTextHash == DeepSeekWebFingerprint.sha256Hex(previous.userText)
                    }?.let { previous to it }
                }
            } else emptyList()
            var rebuiltEmptySession = false
            // A persisted chat identifier is a URL locator, not permission to replay
            // a request whose remote completion is still unconfirmed.
            if (anchorChat != null && !anchorChat.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
                return conflict("CHAT_SALVO_INVALIDO", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Identificador da conversa inválido.")
            }
            if (!allowFresh && anchorKey != null && latest != null && latest.confirmedKey == anchorKey && taken?.matchedKey != anchorKey) {
                taken = chatSessions.fromConfirmed(latest, hashes, turns)
            }
            if (firstLocalRequest && localRun != null && !allowFresh && observed == null && confirmedKey == null &&
                latest != null && priorLink != null && anchorKey != null && taken?.matchedKey != anchorKey) {
                taken = chatSessions.fromMissingRepair(latest, hashes, turns, localRun, priorLink, systemKey) ?: taken
            }
            // A completed local transcript can differ from the wire prefix (e.g. ephemeral
            // memory records were removed). Recover only a new user turn after an exact
            // remote history match, with the same confirmed scope, account and context.
            if (observed == null && localRun != null && scope != null && latest != null && anchorKey != null && !allowFresh &&
                (taken?.matchedKey != anchorKey || taken?.chatId != anchorChat) &&
                firstLocalRequest && !localRun.isEdit && !localRun.previousUnconfirmedDeepSeek &&
                confirmedKey == null && latest.confirmedKey == anchorKey &&
                latest.chatId == anchorChat && latest.systemKey == systemKey &&
                turns.lastOrNull() == ("user" to localRun.userText)) {
                val link = localRun.previousUserMessageId?.let { messageLinks.find(localRun.conversationId, it) }
                    ?.takeIf { it.chatId == latest.chatId && it.modelId == target.modelId && it.accountKey == accountKey }
                if (link != null) {
                    com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
                        "Recuperação do prefixo iniciada | requisição=$reqId | DeepSeekWebBridge_dispatch.kt:dispatchImpl")
                    val recovered = recoverLegacyDeepSeekContinuation(localRun, link, cfg.deepseekWebToken,
                        requireTextOnly = true)
                    if (recovered != null && DeepSeekWebLocalRuns.isActive(localRun) &&
                        chatSessions.latest(scope, target.modelId, accountKey) == latest) {
                        taken = recovered.copy(
                            investigationSeen = latest.investigationSeen,
                            customizationApplied = latest.customizationApplied,
                            effortGuideSeen = latest.effortGuideSeen,
                            instructionHashes = latest.instructionHashes,
                            matchedKey = anchorKey,
                        )
                        com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
                            "Prefixo recuperado por confirmação do histórico | requisição=$reqId | DeepSeekWebBridge_dispatch.kt:dispatchImpl")
                    } else {
                        com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "DeepSeek-Web",
                            "Recuperação do prefixo sem confirmação | requisição=$reqId | DeepSeekWebBridge_dispatch.kt:dispatchImpl")
                    }
                }
            }
            // A saved locator is not a completion receipt. Reconcile the exact remote
            // request, even if subsequent local attempts failed before reaching the provider.
            if (localRun != null && !allowFresh && !localRun.isEdit &&
                (observed != null || (localRun.previousUnconfirmedDeepSeek && recoveryLinks.isNotEmpty()))) {
                if (!firstLocalRequest || confirmedKey != null ||
                    (observed != null && observed.systemKey != systemKey) ||
                    (latest?.systemKey != null && latest.systemKey != systemKey) ||
                    (observed == null && latest?.systemKey == null && (localRun.memoryEpoch ?: 0L) != 0L)) {
                    return conflict("CONTEXTO_RECUPERACAO_DIVERGENTE", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX O contexto da solicitação anterior não corresponde a este turno.")
                }
                val legacy = recoveryLinks.firstOrNull()
                val recoveryChat = observed?.chatId ?: if (observed == null) legacy?.second?.chatId else
                    recoveryLinks.firstOrNull { it.second.promptHash == observed.promptHash }?.second?.chatId
                val promptHash = observed?.promptHash ?: legacy?.second?.promptHash
                if (recoveryChat == null || promptHash == null ||
                    !recoveryChat.matches(Regex("[A-Za-z0-9_-]{1,128}")) ||
                    (anchorChat != null && anchorChat != recoveryChat)) {
                    return conflict("ENDERECO_RECUPERACAO_INDISPONIVEL", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Abra a conversa original na página oficial. Não foi possível confirmar seu endereço.")
                }
                // Reopen the exact known chat; the provider's own verification remains authoritative.
                if (!openDeepSeekChat(recoveryChat) || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure("Não foi possível reabrir a conversa original do DeepSeek.")
                }
                val branch = withContext(Dispatchers.IO) {
                    readDeepSeekHistory(continuationHistoryClient, recoveryChat, cfg.deepseekWebToken)
                }
                if (!DeepSeekWebLocalRuns.isActive(localRun) ||
                    configStore.current().deepseekWebToken != cfg.deepseekWebToken ||
                    (scope != null && chatSessions.latest(scope, target.modelId, accountKey) != latest)) {
                    return conflict("SESSAO_RECUPERACAO_ALTERADA", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX A sessão mudou durante a verificação.")
                }
                val expectedAnswer = if (observed == null) legacy?.first?.answerText else null
                val confirmedPrior = branch != null && recoveryLinks.any { (previous, link) ->
                    val answer = previous.answerText
                    answer != null && link.chatId == recoveryChat && link.promptHash != promptHash &&
                        branch.takeLast(2).size == 2 && branch.takeLast(2).all { it.finished } &&
                        branch.last().textOnly && (branch[branch.lastIndex - 1].textOnly || isDeepSeekFilePrompt(link.promptHash)) &&
                        deepSeekHistorySuffix(branch, link.promptHash, answer)?.isEmpty() == true
                }
                val decision = classifyDeepSeekRecovery(
                    branch, promptHash, observed?.fullPrompt ?: (legacy?.second?.fullPrompt == true),
                    hasConfirmedAnchor = anchorKey != null || recoveryLinks.any { (previous, link) ->
                        previous.answerText != null && link.chatId == recoveryChat
                    },
                    expectedAnswer = expectedAnswer, confirmedPrior = confirmedPrior,
                )
                if (decision == DeepSeekRecoveryDecision.UNCONFIRMED) {
                    return conflict("HISTORICO_RECUPERACAO_NAO_CONFIRMADO", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX A mensagem anterior ainda não pôde ser confirmada. Conclua eventual verificação ou resposta no chat original do DeepSeek e tente novamente.")
                }
                rebuiltEmptySession = decision == DeepSeekRecoveryDecision.EMPTY_SESSION
                taken = DeepSeekWebChatSessions.Continuation(
                    recoveryChat, listOf("user" to localRun.userText),
                    investigationSeen = latest?.investigationSeen == true,
                    customizationApplied = latest?.customizationApplied == true,
                    effortGuideSeen = latest?.effortGuideSeen == true,
                    // The interrupted request may not have delivered its instructions.
                    instructionHashes = emptyMap(), matchedKey = anchorKey,
                )
                com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "DeepSeek-Web",
                    "Continuidade recuperada | estado=$decision | requisição=$reqId | DeepSeekWebBridge_dispatch.kt:dispatchImpl")
            }
            // Match the last confirmed prefix, not just any older prefix of the same chat.
            if (localRun != null && anchorKey != null && !allowFresh &&
                (taken?.matchedKey != anchorKey || taken?.chatId != anchorChat)) {
                return conflict("PREFIXO_CONFIRMADO_DIVERGENTE", "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Não foi possível associar a próxima etapa ao chat original. Nenhum novo chat foi criado.")
            }
            if (localRun != null && !localRun.isEdit && confirmedKey == null) {
                val nextUser = listOf("user" to localRun.userText)
                if (!allowFresh && latest == null && priorLink != null && firstLocalRequest &&
                    !localRun.previousUnconfirmedDeepSeek &&
                    (taken?.newTurns != nextUser || (generation == null && taken?.chatId != priorLink.chatId))) {
                    taken = recoverLegacyDeepSeekContinuation(localRun, priorLink, cfg.deepseekWebToken)
                }
                val unsafeReplay = localRun.previousUnconfirmedDeepSeek &&
                    (taken?.newTurns != nextUser ||
                        (anchorChat != null && taken?.chatId != anchorChat) ||
                        (anchorChat == null && priorLink != null && taken?.chatId != priorLink.chatId))
                val missingLink = taken == null && !allowFresh && (priorLink != null || latest != null)
                if (unsafeReplay || missingLink) {
                    val reason = if (unsafeReplay) "CONTINUIDADE_SEM_CONFIRMACAO" else "VINCULO_CONTINUIDADE_INDISPONIVEL"
                    return conflict(reason, "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Nenhum novo chat foi criado.")
                }
            }
            if (repairingToolFormat && taken?.newTurns != listOf("user" to DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT)) {
                return conflict("REFORMULACAO_DIVERGENTE", "Não foi possível reformular a chamada no chat original.")
            }
            if (localRun?.isEdit == true && taken == null &&
                (!localRun.remoteEditConfirmed || !allowFresh)) {
                return conflict("CONTINUIDADE_EDICAO_INDISPONIVEL", "Não foi possível continuar o chat editado. Nenhuma conversa nova foi criada.")
            }
            val follow = if (taken != null) {
                if (!openDeepSeekChat(taken.chatId)) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure(
                        "Não foi possível reabrir o chat anterior do DeepSeek. Nenhuma conversa nova foi criada."
                    )
                }
                taken
            } else null
            if (follow == null) {
                val reason = when {
                    allowFresh && generation != null && generation == localRun?.authorizedCompactionGeneration -> "compactação confirmada pelo agente"
                    allowFresh -> "remoção explícita da memória"
                    localRun != null -> "primeira sessão deste modelo/conta"
                    else -> "requisição independente"
                }
                logBuffer.info("DeepSeek-Web", "[$reqId] iniciando sessão: $reason.")
                if (!prepareFreshDeepSeekChat() || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure("Não foi possível preparar uma conversa nova no DeepSeek Web.")
                }
            } else if (!ensureLoadedReady()) {
                cleanupRequest(reqId)
                return deepSeekPageFailure("Não foi possível preparar o chat anterior no DeepSeek Web.")
            }
            val promptPlan = if (follow != null && !rebuiltEmptySession) {
                logBuffer.info("DeepSeek-Web", "[$reqId] continuando chat existente (${follow.newTurns.size} mensagem(ns) nova(s)).")
                planDeepSeekWebFollowUp(
                    sourceAsAnthropic, follow.newTurns, terminal, follow.instructionHashes,
                    clearCustomization = follow.customizationApplied,
                )
            } else {
                DeepSeekFollowUpPlan(buildDeepSeekWebPrompt(sourceAsAnthropic, terminal),
                    deepSeekInstructionHashes(sourceAsAnthropic, terminal))
            }
            val promptText = promptPlan.text
            if (turns.isNotEmpty()) {
                val link = if (firstLocalRequest && localRun != null) {
                    localRun.firstRequestStarted = true
                    DeepSeekWebPendingLink(
                        localRun, follow == null || rebuiltEmptySession,
                        if (rebuiltEmptySession) turns.size else follow?.newTurns?.size ?: turns.size,
                        deepSeekWebPromptHash(promptText),
                    )
                } else null
                pendingTurn = DeepSeekWebPendingTurn(
                    hashes.last(), target.modelId, accountKey, link,
                    investigationSeen = follow?.investigationSeen == true || hasInvestigation,
                    customizationApplied = hasCustomization,
                    effortGuideSeen = follow?.effortGuideSeen == true || hasEffortGuide,
                    localRun = localRun, systemKey = systemKey, expectedChatId = follow?.chatId,
                    promptHash = deepSeekWebPromptHash(promptText),
                    instructionHashes = promptPlan.instructionHashes, scope = scope,
                )
            }
            if (configStore.current().deepseekWebToken != cfg.deepseekWebToken) {
                return conflict("CONTA_ALTERADA_ANTES_DO_ENVIO", "A conta DeepSeek mudou antes do envio.")
            }
            sendDeepSeekPrompt(reqId, promptText, follow?.chatId, deepThinkEnabled)
            localRun?.compactionGeneration = generation

            val firstEvent = withTimeoutOrNull(90_000L) { channel.receive() }
            return handleDeepSeekFirstEvent(
                reqId, channel, firstEvent, clientFormat, target, requestedModel, stream, terminal,
                localRun = localRun,
            )
        } catch (ce: CancellationException) {
            try {
                withContext(NonCancellable) { runCatching { persistObservedDeepSeekChat(reqId, pendingTurn) } }
            } finally {
                cleanupRequest(reqId)
            }
            throw ce
        } catch (e: Exception) {
            com.example.fcc.diagnostics.DiagnosticLog.exception("DeepSeek-Web", e)
            try {
                runCatching { persistObservedDeepSeekChat(reqId, pendingTurn) }
            } finally {
                cleanupRequest(reqId)
            }
            return AttemptResult.NetworkError(e.message ?: "Erro no proxy WebView DeepSeek")
        }
    }

internal fun deepSeekMemoryEpoch(systemKey: String?): Long =
    systemKey?.substringAfter(":memory-epoch:", "0")?.toLongOrNull() ?: 0L

internal fun deepSeekMayStartNewGeneration(
    priorSystem: String?, generation: String?, authorizedGeneration: String?, memoryEpoch: Long?,
): Boolean {
    val previousGeneration = priorSystem?.substringAfter(":compact:", "")?.substringBefore(':')
    if (generation != null && generation == authorizedGeneration && generation != previousGeneration) return true
    // Deleting local memory must not continue a remote context containing removed notes.
    return priorSystem != null && memoryEpoch != null && memoryEpoch > deepSeekMemoryEpoch(priorSystem)
}

private suspend fun DeepSeekWebBridge.recoverLegacyDeepSeekContinuation(
    run: DeepSeekWebLocalRun, link: DeepSeekWebMessageLink, token: String,
    requireTextOnly: Boolean = false,
): DeepSeekWebChatSessions.Continuation? {
    if ((run.memoryEpoch ?: 0L) != 0L) return null
    val previousText = run.previousUserText ?: return null
    val answer = run.previousAnswerText ?: return null
    if (DeepSeekWebFingerprint.sha256Hex(previousText) != link.userTextHash) return null
    val branch = withContext(Dispatchers.IO) { readDeepSeekHistory(continuationHistoryClient, link.chatId, token) }
        ?: return null
    if (configStore.current().deepseekWebToken != token ||
        deepSeekHistorySuffix(branch, link.promptHash, answer)?.isEmpty() != true) return null
    if (requireTextOnly && (branch.size < 2 || branch.takeLast(2).any { !it.finished } ||
            !branch.last().textOnly || (!branch[branch.lastIndex - 1].textOnly && !isDeepSeekFilePrompt(link.promptHash)))) return null
    logBuffer.info("DeepSeek-Web", "Continuidade legada confirmada no histórico remoto.")
    return DeepSeekWebChatSessions.Continuation(link.chatId, listOf("user" to run.userText))
}

/** Only a finished reply to the exact previously submitted prompt permits safe continuation. */
internal fun deepSeekFinishedRemoteReplyFor(
    branch: List<DeepSeekHistoryMessage>, promptHash: String,
): Boolean {
    val response = branch.lastOrNull() ?: return false
    val request = branch.getOrNull(branch.size - 2) ?: return false
    return response.role == "assistant" && response.finished && response.textOnly &&
        response.text.isNotBlank() &&
        listOf("<fcc-terminal", "</fcc-terminal", "DSML", "[FCC_PENDING_TOOL]",
            "[tool:", "[Resultado da ferramenta]", "[MEMÓRIA INTERNA", "[Instruções]")
            .none { response.text.contains(it, ignoreCase = true) } &&
        request.role == "user" && request.finished && (request.textOnly || isDeepSeekFilePrompt(promptHash)) &&
        response.parentId == request.id && deepSeekHistoryMatchesPrompt(request, promptHash)
}

internal enum class DeepSeekRecoveryDecision {
    REPLY_CONFIRMED, EMPTY_REPLY, EMPTY_SESSION, PRIOR_REPLY_CONFIRMED, UNCONFIRMED,
}

internal fun classifyDeepSeekRecovery(
    branch: List<DeepSeekHistoryMessage>?, promptHash: String, fullPrompt: Boolean,
    hasConfirmedAnchor: Boolean, expectedAnswer: String?, confirmedPrior: Boolean,
): DeepSeekRecoveryDecision {
    if (branch == null) return DeepSeekRecoveryDecision.UNCONFIRMED
    if (branch.isEmpty()) return if (fullPrompt && !hasConfirmedAnchor)
        DeepSeekRecoveryDecision.EMPTY_SESSION else DeepSeekRecoveryDecision.UNCONFIRMED
    if (expectedAnswer != null && deepSeekHistorySuffix(branch, promptHash, expectedAnswer)?.isEmpty() != true)
        return DeepSeekRecoveryDecision.UNCONFIRMED
    if (deepSeekFinishedRemoteReplyFor(branch, promptHash)) return DeepSeekRecoveryDecision.REPLY_CONFIRMED
    val answer = branch.last()
    val request = branch.getOrNull(branch.size - 2)
    // FINISHED without content is a terminal remote turn, not a successful answer.
    if (expectedAnswer == null && answer.role == "assistant" && answer.finished && answer.textOnly &&
        answer.text.isBlank() && request?.role == "user" && request.finished && (request.textOnly || isDeepSeekFilePrompt(promptHash)) &&
        answer.parentId == request.id && deepSeekHistoryMatchesPrompt(request, promptHash))
        return DeepSeekRecoveryDecision.EMPTY_REPLY
    // Absence alone is not proof: the actual remote tip must be the earlier known reply.
    if (confirmedPrior && branch.none { it.role == "user" && deepSeekHistoryMatchesPrompt(it, promptHash) })
        return DeepSeekRecoveryDecision.PRIOR_REPLY_CONFIRMED
    return DeepSeekRecoveryDecision.UNCONFIRMED
}

private fun DeepSeekWebBridge.deepSeekPageFailure(message: String): AttemptResult =
    if (pageLoginRequired) AttemptResult.HttpError(401, "O DeepSeek solicitou novo login. Reconecte a conta.")
    else AttemptResult.NetworkError(message)
