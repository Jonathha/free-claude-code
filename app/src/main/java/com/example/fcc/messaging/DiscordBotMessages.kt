package com.example.fcc.messaging

import com.example.fcc.model.FccConfig
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.atomic.AtomicLong

internal suspend fun handleDiscordMessage(
    client: OkHttpClient,
    token: String,
    channelId: String,
    content: String,
    cfg: FccConfig,
    conversationHistory: MessagingConversationHistory,
    processedCount: AtomicLong,
    runPrompt: suspend (String, String, FccConfig) -> String,
    stop: () -> Unit,
) {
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
