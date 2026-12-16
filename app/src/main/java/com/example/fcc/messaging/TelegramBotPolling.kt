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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal fun startTelegramPolling(
    cfg: FccConfig,
    scope: CoroutineScope,
    _state: MutableStateFlow<BotRuntimeState>,
    logBuffer: ProxyLogBuffer,
    messageHandler: suspend (OkHttpClient, String, JsonObject) -> Unit,
): Job? {
    val token = cfg.telegramBotToken.trim()
    if (token.isBlank()) {
        _state.value = BotRuntimeState.Error(MessagingPlatform.TELEGRAM, "Missing TELEGRAM_BOT_TOKEN")
        return null
    }
    val client = buildHttpClient(cfg.telegramProxyUrl)
    _state.value = BotRuntimeState.Running(MessagingPlatform.TELEGRAM, "Polling Telegram getUpdates")
    logBuffer.info("Telegram", "Started Telegram bot polling")

    return scope.launch {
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
                        messageHandler(client, token, msg)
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
