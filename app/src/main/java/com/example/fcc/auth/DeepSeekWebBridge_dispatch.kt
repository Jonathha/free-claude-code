package com.example.fcc.auth

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT
import com.example.fcc.agent.isDeepSeekToolFormatRepair
import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import kotlinx.coroutines.CancellationException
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
            val generation = deepSeekCompactionGeneration(sourceAsAnthropic)
            if (localRun?.unconfirmedSubmission == true) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(409, "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX A última solicitação ainda não foi confirmada. Nenhuma chamada foi repetida nem um novo chat criado.")
            }
            val repairingToolFormat = isDeepSeekToolFormatRepair(sourceAsAnthropic)
            if (repairingToolFormat && (localRun?.firstRequestStarted != true || terminal == null ||
                (localRun.isEdit && !localRun.remoteEditConfirmed))) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(409, "A sessão original da ferramenta não está disponível.")
            }
            val firstLocalRequest = localRun != null && !localRun.firstRequestStarted &&
                turns.lastOrNull() == ("user" to localRun.userText)
            if (localRun?.isEdit == true && !localRun.remoteEditConfirmed) {
                if (!firstLocalRequest || localRun.remoteEditAttempted) {
                    cleanupRequest(reqId)
                    return AttemptResult.HttpError(409, "Edição DeepSeek sem confirmação. Nenhuma nova conversa foi criada.")
                }
                val editTarget = resolveEditTarget(localRun, turns, target.modelId, accountKey)
                if (editTarget == null) {
                    cleanupRequest(reqId)
                    return AttemptResult.HttpError(409, "Não foi possível associar com segurança a mensagem ao chat original do DeepSeek.")
                }
                if (!openDeepSeekChat(editTarget.chatId) || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure("Não foi possível abrir a conversa original para edição.")
                }
                if (editTarget.freshCount > turns.size) {
                    cleanupRequest(reqId)
                    return AttemptResult.HttpError(409, "O contexto original da mensagem não está disponível.")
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
                    instructionHashes = replacementPlan?.instructionHashes.orEmpty(),
                )
                editDeepSeekPrompt(reqId, editTarget, localRun.userText, replacement, deepThinkEnabled)
                val firstEvent = withTimeoutOrNull(30_000L) { channel.receive() }
                return handleDeepSeekFirstEvent(
                    reqId, channel, firstEvent, clientFormat, target, requestedModel, stream, terminal,
                    localRun = localRun,
                )
            }

            val taken = chatSessions.find(hashes, turns, target.modelId, accountKey)
            val confirmedKey = localRun?.confirmedRequestKey
            if (localRun != null && confirmedKey != null && localRun.confirmedSystemKey == systemKey &&
                (hashes.indexOf(confirmedKey) !in 1 until turns.size || taken?.chatId != localRun.confirmedChatId)) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(409, "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Não foi possível associar a próxima etapa ao chat original. Nenhum novo chat foi criado.")
            }
            // A verified prior local message must not silently fall back to a fresh remote chat.
            // Explicit compaction and the isolated project-memory system key retain their existing behavior.
            if (localRun != null && !localRun.isEdit && confirmedKey == null) {
                val priorLink = localRun.previousUserMessageId?.let { messageLinks.find(localRun.conversationId, it) }
                val unsafeReplay = localRun.previousUnconfirmedDeepSeek &&
                    (taken?.newTurns != listOf("user" to localRun.userText) ||
                        (priorLink != null && taken?.chatId != priorLink.chatId))
                val missingLink = taken == null && generation == null && !systemKey.contains(":project-memory:") &&
                    priorLink != null && priorLink.modelId == target.modelId && priorLink.accountKey == accountKey
                if (unsafeReplay || missingLink) {
                    cleanupRequest(reqId)
                    return AttemptResult.HttpError(409, "$DEEPSEEK_UNCONFIRMED_SESSION_PREFIX Nenhum novo chat foi criado.")
                }
            }
            if (repairingToolFormat && taken?.newTurns != listOf("user" to DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT)) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(409, "Não foi possível reformular a chamada no chat original.")
            }
            if (localRun?.isEdit == true && taken == null &&
                (!localRun.remoteEditConfirmed || generation == null || generation == localRun.compactionGeneration)) {
                cleanupRequest(reqId)
                return AttemptResult.HttpError(409, "Não foi possível continuar o chat editado. Nenhuma conversa nova foi criada.")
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
                if (generation != null) {
                    logBuffer.info("DeepSeek-Web", "[$reqId] iniciando sessão para contexto compactado.")
                }
                if (!prepareFreshDeepSeekChat() || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return deepSeekPageFailure("Não foi possível preparar uma conversa nova no DeepSeek Web.")
                }
            } else if (!ensureLoadedReady()) {
                cleanupRequest(reqId)
                return deepSeekPageFailure("Não foi possível preparar o chat anterior no DeepSeek Web.")
            }
            val promptPlan = if (follow != null) {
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
                        localRun, follow == null, follow?.newTurns?.size ?: turns.size,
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
                    instructionHashes = promptPlan.instructionHashes,
                )
            }
            sendDeepSeekPrompt(reqId, promptText, follow?.chatId, deepThinkEnabled)
            localRun?.compactionGeneration = generation

            val firstEvent = withTimeoutOrNull(30_000L) { channel.receive() }
            return handleDeepSeekFirstEvent(
                reqId, channel, firstEvent, clientFormat, target, requestedModel, stream, terminal,
                localRun = localRun,
            )
        } catch (ce: CancellationException) {
            cleanupRequest(reqId)
            throw ce
        } catch (e: Exception) {
            cleanupRequest(reqId)
            return AttemptResult.NetworkError(e.message ?: "Erro no proxy WebView DeepSeek")
        }
    }

private fun DeepSeekWebBridge.deepSeekPageFailure(message: String): AttemptResult =
    if (pageLoginRequired) AttemptResult.HttpError(401, "O DeepSeek solicitou novo login. Reconecte a conta.")
    else AttemptResult.NetworkError(message)
