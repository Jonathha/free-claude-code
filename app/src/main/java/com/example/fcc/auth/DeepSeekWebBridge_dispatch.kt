package com.example.fcc.auth

import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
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
            val promptText = buildDeepSeekWebPrompt(sourceAsAnthropic, terminal)
            val thinking = target.modelId.contains("reasoner", ignoreCase = true) ||
                target.modelId.contains("r1", ignoreCase = true) ||
                target.modelId.contains("thinking", ignoreCase = true) ||
                target.reasoning in setOf(
                    ReasoningPreference.HIGH,
                    ReasoningPreference.XHIGH,
                    ReasoningPreference.MAX,
                )

            sendDeepSeekPrompt(reqId, promptText, thinking, cfg.deepseekWebToken)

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
