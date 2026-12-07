package com.example.fcc.messaging

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicLong

internal suspend fun handleTelegramMessage(
    client: OkHttpClient,
    token: String,
    msg: JsonObject,
    cfg: FccConfig,
    conversationHistory: MessagingConversationHistory,
    processedCount: AtomicLong,
    runPrompt: suspend (String, String, FccConfig) -> String,
    stop: () -> Unit,
) {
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
