package com.example.fcc.auth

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
        val cfg = configStore.current()
        if (cfg.deepseekWebToken.isBlank()) {
            return AttemptResult.HttpError(401, "Conta DeepSeek Web não conectada.")
        }
        requestMutex.lock()
        pendingTurn = null
        turnCompleted = false
        val reqId = UUID.randomUUID().toString().take(12)
        val channel = Channel<DeepSeekStreamEvent>(Channel.UNLIMITED)
        activeStreams[reqId] = channel

        try {
            val loaded = ensureLoadedReady()
            if (!loaded) {
                cleanupRequest(reqId)
                return AttemptResult.NetworkError("Não foi possível carregar chat.deepseek.com em segundo plano.")
            }
            val terminal = if (stream && clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES) {
                DeepSeekWebTerminal.forRequest(sourceAsAnthropic, reqId)
            } else {
                null
            }
            val turns = deepSeekWebTurns(sourceAsAnthropic)
            val hashes = DeepSeekWebFingerprint.chain(deepSeekWebSystemKey(sourceAsAnthropic), turns)
            val accountKey = DeepSeekWebFingerprint.sha256Hex(cfg.deepseekWebToken)
            val taken = chatSessions.take(hashes, turns, target.modelId, accountKey)
            val follow = if (taken != null && openDeepSeekChat(taken.chatId)) taken else null
            if (follow == null) {
                if (taken != null) {
                    logBuffer.info("DeepSeek-Web", "[$reqId] chat anterior indisponível; abrindo conversa nova com histórico.")
                }
                if (!prepareFreshDeepSeekChat() || !ensureLoadedReady()) {
                    cleanupRequest(reqId)
                    return AttemptResult.NetworkError("Não foi possível preparar uma conversa nova no DeepSeek Web.")
                }
            } else if (!ensureLoadedReady()) {
                cleanupRequest(reqId)
                return AttemptResult.NetworkError("Não foi possível preparar o chat anterior no DeepSeek Web.")
            }
            val promptText = if (follow != null) {
                logBuffer.info("DeepSeek-Web", "[$reqId] continuando chat existente (${follow.newTurns.size} mensagem(ns) nova(s)).")
                buildDeepSeekWebFollowUp(follow.newTurns, terminal)
            } else {
                buildDeepSeekWebPrompt(sourceAsAnthropic, terminal)
            }
            if (turns.isNotEmpty()) {
                pendingTurn = DeepSeekWebPendingTurn(hashes.last(), target.modelId, accountKey)
            }
            sendDeepSeekPrompt(reqId, promptText, cfg.deepseekWebToken, follow?.chatId)

            val firstEvent = withTimeoutOrNull(30_000L) { channel.receive() }
            return handleDeepSeekFirstEvent(
                reqId, channel, firstEvent, clientFormat, target, requestedModel, stream, terminal,
            )
        } catch (ce: CancellationException) {
            cleanupRequest(reqId)
            throw ce
        } catch (e: Exception) {
            cleanupRequest(reqId)
            return AttemptResult.NetworkError(e.message ?: "Erro no proxy WebView DeepSeek")
        }
    }
