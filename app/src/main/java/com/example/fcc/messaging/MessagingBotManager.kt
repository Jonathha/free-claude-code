package com.example.fcc.messaging

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.WebSocket
import java.util.concurrent.atomic.AtomicLong

class MessagingBotManager(
    private val configStore: SecureConfigStore,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<BotRuntimeState>(BotRuntimeState.Stopped)
    val state: StateFlow<BotRuntimeState> = _state.asStateFlow()

    private val conversationHistory = MessagingConversationHistory()
    private val processedCount = AtomicLong(0L)
    private var activeJob: Job? = null
    private var discordSocket: WebSocket? = null

    fun startIfConfigured() {
        val cfg = configStore.current()
        when (cfg.messagingPlatform) {
            MessagingPlatform.NONE -> stop()
            MessagingPlatform.TELEGRAM -> startTelegram(cfg)
            MessagingPlatform.DISCORD -> startDiscord(cfg)
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        discordSocket?.close(1000, "Stopped")
        discordSocket = null
        if (_state.value != BotRuntimeState.Stopped) {
            _state.value = BotRuntimeState.Stopped
            logBuffer.info("Messaging", "Messaging bot stopped")
        }
    }

    private fun startTelegram(cfg: FccConfig) {
        stop()
        activeJob = startTelegramPolling(cfg, scope, _state, logBuffer) { client, token, message ->
            handleTelegramMessage(
                client, token, message, configStore.current(), conversationHistory, processedCount, ::runPrompt, ::stop,
            )
        }
    }

    private fun startDiscord(cfg: FccConfig) {
        stop()
        discordSocket = startDiscordGateway(cfg, scope, _state, logBuffer) { client, token, channelId, content ->
            handleDiscordMessage(
                client, token, channelId, content, configStore.current(), conversationHistory, processedCount, ::runPrompt, ::stop,
            )
        }
    }

    private suspend fun runPrompt(sessionKey: String, userText: String, cfg: FccConfig): String =
        runMessagingPrompt(sessionKey, userText, cfg, conversationHistory, processedCount, providerClient)
}
