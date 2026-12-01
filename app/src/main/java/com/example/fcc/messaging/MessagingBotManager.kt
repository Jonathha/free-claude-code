package com.example.fcc.messaging

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyDispatchResult
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

sealed interface BotRuntimeState {
    data object Stopped : BotRuntimeState
    data class Running(val platform: MessagingPlatform, val detail: String) : BotRuntimeState
    data class Error(val platform: MessagingPlatform, val message: String) : BotRuntimeState
}

class MessagingBotManager(
    private val configStore: SecureConfigStore,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<BotRuntimeState>(BotRuntimeState.Stopped)
    val state: StateFlow<BotRuntimeState> = _state.asStateFlow()

    private val conversationHistory = linkedMapOf<String, MutableList<Pair<String, String>>>()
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
        val token = cfg.telegramBotToken.trim()
        if (token.isBlank()) {
            _state.value = BotRuntimeState.Error(MessagingPlatform.TELEGRAM, "Missing TELEGRAM_BOT_TOKEN")
            return
        }
        val client = buildHttpClient(cfg.telegramProxyUrl)
        _state.value = BotRuntimeState.Running(MessagingPlatform.TELEGRAM, "Polling Telegram getUpdates")
        logBuffer.info("Telegram", "Started Telegram bot polling")

        activeJob = scope.launch {
            var offset = 0L
            while (isActive) {
                try {
                    val url = "https://api.telegram.org/bot$token/getUpdates?timeout=25&offset=$offset"
                    val req = Request.Builder().url(url).get().build()
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            _state.value = BotRuntimeState.Error(MessagingPlatform.TELEGRAM, "HTTP ${resp.code}")
                            delay(4000)
                            return@use
                        }
                        _state.value = BotRuntimeState.Running(MessagingPlatform.TELEGRAM, "Connected & polling")
                        val root = WireTranslators.parseObject(body)
                        val results = root["result"] as? JsonArray ?: JsonArray(emptyList())
                        for (el in results) {
                            val upd = el as? JsonObject ?: continue
                            val updId = upd["update_id"]?.jsonPrimitiveOrNull()?.longOrNull ?: continue
                            offset = maxOf(offset, updId + 1)
                            val msg = upd["message"] as? JsonObject ?: continue
                            handleTelegramMessage(client, token, msg)
                        }
                    }
                } catch (e: Exception) {
                    if (!isActive) break
                    logBuffer.warn("Telegram", "Poll error: ${e.message}")
                    delay(3000)
                }
            }
        }
    }

    private suspend fun handleTelegramMessage(client: OkHttpClient, token: String, msg: JsonObject) {
        val cfg = configStore.current()
        val chatId = (msg["chat"] as? JsonObject)?.get("id")?.jsonPrimitiveOrNull()?.contentOrNull ?: return
        val fromId = (msg["from"] as? JsonObject)?.get("id")?.jsonPrimitiveOrNull()?.contentOrNull ?: chatId
        val allowed = cfg.allowedTelegramUserId.trim()
        if (allowed.isNotBlank() && allowed != fromId && allowed != chatId) {
            sendTelegramMessage(client, token, chatId, "Unauthorized user ID: $fromId")
            return
        }

        var text = msg["text"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (text.isEmpty() && cfg.voiceNoteEnabled) {
            val fileId = (msg["voice"] as? JsonObject)?.get("file_id")?.jsonPrimitiveOrNull()?.contentOrNull
                ?: (msg["audio"] as? JsonObject)?.get("file_id")?.jsonPrimitiveOrNull()?.contentOrNull
            if (!fileId.isNullOrBlank()) {
                text = transcribeTelegramAudio(client, token, fileId, cfg).orEmpty()
                if (text.isBlank()) {
                    sendTelegramMessage(client, token, chatId, "Could not transcribe voice note (verify NVIDIA NIM key).")
                    return
                }
            }
        }
        if (text.isBlank()) return

        when {
            text == "/start" -> sendTelegramMessage(
                client, token, chatId,
                "Free Claude Code Android Bot ready.\nActive model: ${cfg.model}\nCommands: /stats, /clear, /stop"
            )
            text == "/clear" -> {
                conversationHistory.remove("tg:$chatId")
                sendTelegramMessage(client, token, chatId, "Session history cleared.")
            }
            text == "/stats" -> sendTelegramMessage(
                client, token, chatId,
                "Model: ${cfg.model}\nMessages handled: ${processedCount.get()}\nProxy auth: ${cfg.proxyAuthEnabled}"
            )
            text == "/stop" -> {
                sendTelegramMessage(client, token, chatId, "Stopping messaging bot.")
                stop()
            }
            else -> {
                val reply = runPrompt("tg:$chatId", text, cfg)
                sendTelegramMessage(client, token, chatId, reply.take(4000))
            }
        }
    }

    private fun transcribeTelegramAudio(client: OkHttpClient, token: String, fileId: String, cfg: FccConfig): String? {
        val nimKey = cfg.apiKeysFor("nvidia_nim").firstOrNull() ?: return null
        return runCatching {
            val infoReq = Request.Builder().url("https://api.telegram.org/bot$token/getFile?file_id=$fileId").get().build()
            val filePath = client.newCall(infoReq).execute().use { r ->
                val obj = WireTranslators.parseObject(r.body?.string().orEmpty())
                (obj["result"] as? JsonObject)?.get("file_path")?.jsonPrimitiveOrNull()?.contentOrNull
            } ?: return null

            val dlReq = Request.Builder().url("https://api.telegram.org/file/bot$token/$filePath").get().build()
            val audioBytes = client.newCall(dlReq).execute().use { it.body?.bytes() } ?: return null

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", cfg.whisperModel)
                .addFormDataPart("file", "voice.ogg", audioBytes.toRequestBody("audio/ogg".toMediaType()))
                .build()
            val sttReq = Request.Builder()
                .url("https://integrate.api.nvidia.com/v1/audio/transcriptions")
                .header("Authorization", "Bearer $nimKey")
                .post(multipart)
                .build()
            client.newCall(sttReq).execute().use { r ->
                if (!r.isSuccessful) return null
                WireTranslators.parseObject(r.body?.string().orEmpty())["text"]?.jsonPrimitiveOrNull()?.contentOrNull
            }
        }.getOrNull()
    }

    private fun sendTelegramMessage(client: OkHttpClient, token: String, chatId: String, text: String) {
        val payload = buildJsonObject {
            put("chat_id", chatId)
            put("text", text)
        }
        val req = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendMessage")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    private fun startDiscord(cfg: FccConfig) {
        stop()
        val token = cfg.discordBotToken.trim()
        if (token.isBlank()) {
            _state.value = BotRuntimeState.Error(MessagingPlatform.DISCORD, "Missing DISCORD_BOT_TOKEN")
            return
        }
        val client = buildHttpClient("")
        _state.value = BotRuntimeState.Running(MessagingPlatform.DISCORD, "Connecting to Discord Gateway v10")
        logBuffer.info("Discord", "Connecting Discord Gateway")

        val wsReq = Request.Builder().url("wss://gateway.discord.gg/?v=10&encoding=json").build()
        var heartbeatJob: Job? = null
        var seq: Long? = null

        discordSocket = client.newWebSocket(wsReq, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val frame = runCatching { WireTranslators.parseObject(text) }.getOrNull() ?: return
                frame["s"]?.jsonPrimitiveOrNull()?.longOrNull?.let { seq = it }
                val op = frame["op"]?.jsonPrimitiveOrNull()?.intOrNull
                val eventType = frame["t"]?.jsonPrimitiveOrNull()?.contentOrNull

                if (op == 10) { // HELLO
                    val intervalMs = ((frame["d"] as? JsonObject)?.get("heartbeat_interval")?.jsonPrimitiveOrNull()?.longOrNull ?: 41250L)
                    heartbeatJob?.cancel()
                    heartbeatJob = scope.launch {
                        while (isActive) {
                            val hb = buildJsonObject {
                                put("op", 1)
                                if (seq != null) put("d", seq!!) else put("d", kotlinx.serialization.json.JsonNull)
                            }
                            webSocket.send(hb.toString())
                            delay(intervalMs)
                        }
                    }
                    val identify = buildJsonObject {
                        put("op", 2)
                        put("d", buildJsonObject {
                            put("token", token)
                            put("intents", (1 shl 0) or (1 shl 9) or (1 shl 12) or (1 shl 15))
                            put("properties", buildJsonObject {
                                put("os", "android")
                                put("browser", "fcc-android")
                                put("device", "fcc-android")
                            })
                        })
                    }
                    webSocket.send(identify.toString())
                } else if (op == 0 && eventType == "READY") {
                    _state.value = BotRuntimeState.Running(MessagingPlatform.DISCORD, "Discord Gateway Connected")
                    logBuffer.info("Discord", "Gateway READY")
                } else if (op == 0 && eventType == "MESSAGE_CREATE") {
                    val d = frame["d"] as? JsonObject ?: return
                    val isBot = (d["author"] as? JsonObject)?.get("bot")?.jsonPrimitiveOrNull()?.contentOrNull == "true"
                    if (isBot) return
                    val channelId = d["channel_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return
                    val content = d["content"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
                    if (content.isBlank()) return
                    scope.launch { handleDiscordMessage(client, token, channelId, content) }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                val msg = t.message ?: "Discord WebSocket disconnected"
                _state.value = BotRuntimeState.Error(MessagingPlatform.DISCORD, msg)
                logBuffer.warn("Discord", msg)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                if (_state.value is BotRuntimeState.Running) {
                    _state.value = BotRuntimeState.Stopped
                }
            }
        })
    }

    private suspend fun handleDiscordMessage(client: OkHttpClient, token: String, channelId: String, content: String) {
        val cfg = configStore.current()
        val allowedChannels = cfg.allowedDiscordChannels.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (allowedChannels.isNotEmpty() && channelId !in allowedChannels) return

        when (content) {
            "/clear" -> {
                conversationHistory.remove("dc:$channelId")
                sendDiscordMessage(client, token, channelId, "History cleared.")
            }
            "/stats" -> sendDiscordMessage(
                client, token, channelId,
                "FCC Android Model: `${cfg.model}` | Messages: `${processedCount.get()}`"
            )
            "/stop" -> {
                sendDiscordMessage(client, token, channelId, "Stopping Discord bot.")
                stop()
            }
            else -> {
                val reply = runPrompt("dc:$channelId", content, cfg)
                sendDiscordMessage(client, token, channelId, reply.take(1950))
            }
        }
    }

    private fun sendDiscordMessage(client: OkHttpClient, token: String, channelId: String, content: String) {
        val body = buildJsonObject { put("content", content) }
        val req = Request.Builder()
            .url("https://discord.com/api/v10/channels/$channelId/messages")
            .header("Authorization", "Bot $token")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    private suspend fun runPrompt(sessionKey: String, userText: String, cfg: FccConfig): String {
        processedCount.incrementAndGet()
        val hist = conversationHistory.getOrPut(sessionKey) { mutableListOf() }
        hist += ("user" to userText)
        if (hist.size > 20) hist.removeAt(0)

        val messagesArr = buildJsonArray {
            hist.forEach { (role, txt) ->
                add(buildJsonObject {
                    put("role", role)
                    put("content", txt)
                })
            }
        }
        val reqJson = buildJsonObject {
            put("model", cfg.model)
            put("max_tokens", 2048)
            put("messages", messagesArr)
        }
        val route = cfg.resolveRoute(cfg.model)
        return when (val res = providerClient.dispatch(ClientWireFormat.ANTHROPIC_MESSAGES, reqJson, route, stream = false)) {
            is ProxyDispatchResult.JsonSuccess -> {
                val reply = res.body["content"]?.jsonArray
                    ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull }
                    ?.joinToString("\n")
                    .orEmpty()
                    .ifBlank { "(empty response)" }
                hist += ("assistant" to reply)
                reply
            }
            is ProxyDispatchResult.Failure -> "Error (${res.statusCode}): ${res.message}"
            is ProxyDispatchResult.SseSuccess -> "(streaming unsupported in bot)"
        }
    }

    private fun buildHttpClient(proxyUrl: String): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
        if (proxyUrl.isNotBlank()) {
            runCatching {
                val uri = URI(proxyUrl.trim())
                if (!uri.host.isNullOrBlank() && uri.port > 0) {
                    val type = if (uri.scheme?.startsWith("socks") == true) Proxy.Type.SOCKS else Proxy.Type.HTTP
                    builder.proxy(Proxy(type, InetSocketAddress(uri.host, uri.port)))
                }
            }
        }
        return builder.build()
    }
}
