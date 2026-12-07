package com.example.fcc.messaging

import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

internal fun startDiscordGateway(
    cfg: FccConfig,
    scope: CoroutineScope,
    _state: MutableStateFlow<BotRuntimeState>,
    logBuffer: ProxyLogBuffer,
    messageHandler: suspend (OkHttpClient, String, String, String) -> Unit,
): WebSocket? {
    val token = cfg.discordBotToken.trim()
    if (token.isBlank()) {
        _state.value = BotRuntimeState.Error(MessagingPlatform.DISCORD, "Missing DISCORD_BOT_TOKEN")
        return null
    }
    val client = buildHttpClient("")
    _state.value = BotRuntimeState.Running(MessagingPlatform.DISCORD, "Connecting to Discord Gateway v10")
    logBuffer.info("Discord", "Connecting Discord Gateway")

    val wsReq = Request.Builder().url("wss://gateway.discord.gg/?v=10&encoding=json").build()
    var heartbeatJob: Job? = null
    var seq: Long? = null

    return client.newWebSocket(wsReq, object : WebSocketListener() {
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
                scope.launch { messageHandler(client, token, channelId, content) }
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
