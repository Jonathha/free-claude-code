package com.example.fcc.messaging

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyDispatchResult
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.util.concurrent.atomic.AtomicLong

internal suspend fun runMessagingPrompt(
    sessionKey: String,
    userText: String,
    cfg: FccConfig,
    conversationHistory: MessagingConversationHistory,
    processedCount: AtomicLong,
    providerClient: ProviderHttpClient,
): String {
    processedCount.incrementAndGet()
    val pending = conversationHistory.begin(sessionKey, userText)

    val messagesArr = buildJsonArray {
        pending.messages.forEach { (role, txt) ->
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
            pending.complete(reply)
            reply
        }
        is ProxyDispatchResult.Failure -> "Error (${res.statusCode}): ${res.message}"
        is ProxyDispatchResult.SseSuccess -> "(streaming unsupported in bot)"
    }
}
