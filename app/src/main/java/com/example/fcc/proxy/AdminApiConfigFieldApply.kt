package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

internal fun applyAdminConfigField(cfg: FccConfig, key: String, el: JsonElement): FccConfig {
    val strVal = when (el) {
        is JsonNull -> null
        is JsonPrimitive -> if (el.contentOrNull == "__FCC_NULL__") null else el.contentOrNull
        else -> el.toString()
    }
    if (strVal == "********") return cfg

    // Match provider credential env keys
    val providerForEnv = ProviderCatalog.ALL.firstOrNull { it.credentialEnv == key }
    if (providerForEnv != null) {
        val keys = when (el) {
            is JsonArray -> el.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() && it != "********" }
                    is JsonObject -> item["value"]?.jsonPrimitiveOrNull()?.contentOrNull?.takeIf { it.isNotBlank() && it != "********" }
                    else -> null
                }
            }
            else -> strVal?.split("\n", ",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        }
        return cfg.copy(providerApiKeys = cfg.providerApiKeys + (providerForEnv.providerId to keys))
    }

    return applyAdminModelField(cfg, key, el, strVal) ?: when (key) {
        "PORT" -> cfg.copy(port = (strVal?.toIntOrNull() ?: cfg.port).coerceIn(1024, 65535))
        "PROXY_AUTH_ENABLED" -> cfg.copy(proxyAuthEnabled = el.jsonPrimitiveOrNull()?.booleanOrNull ?: (strVal == "true"))
        "PROXY_AUTH_TOKEN" -> cfg.copy(proxyAuthToken = strVal ?: cfg.proxyAuthToken)
        "PROVIDER_RATE_LIMIT" -> cfg.copy(providerRateLimit = (strVal?.toIntOrNull() ?: cfg.providerRateLimit).coerceIn(0, 1000))
        "PROVIDER_RATE_WINDOW" -> cfg.copy(providerRateWindow = (strVal?.toIntOrNull() ?: cfg.providerRateWindow).coerceIn(1, 3600))
        "PROVIDER_MAX_CONCURRENCY" -> cfg.copy(providerMaxConcurrency = (strVal?.toIntOrNull() ?: cfg.providerMaxConcurrency).coerceIn(1, 32))
        "PROVIDER_MAX_ATTEMPTS" -> cfg.copy(providerMaxAttempts = (strVal?.toIntOrNull() ?: cfg.providerMaxAttempts).coerceIn(1, 10))
        "MESSAGING_PLATFORM" -> cfg.copy(messagingPlatform = MessagingPlatform.fromWire(strVal))
        "TELEGRAM_BOT_TOKEN" -> cfg.copy(telegramBotToken = strVal.orEmpty())
        "ALLOWED_TELEGRAM_USER_ID" -> cfg.copy(allowedTelegramUserId = strVal.orEmpty())
        "DISCORD_BOT_TOKEN" -> cfg.copy(discordBotToken = strVal.orEmpty())
        "ALLOWED_DISCORD_CHANNELS" -> cfg.copy(allowedDiscordChannels = strVal.orEmpty())
        "MESSAGING_RATE_LIMIT" -> cfg.copy(messagingRateLimit = (strVal?.toIntOrNull() ?: cfg.messagingRateLimit).coerceIn(1, 100))
        "MESSAGING_RATE_WINDOW" -> cfg.copy(messagingRateWindow = strVal?.toDoubleOrNull() ?: cfg.messagingRateWindow)
        "VOICE_NOTE_ENABLED" -> cfg.copy(voiceNoteEnabled = el.jsonPrimitiveOrNull()?.booleanOrNull ?: (strVal == "true"))
        "ENABLE_WEB_SERVER_TOOLS" -> cfg.copy(enableWebServerTools = el.jsonPrimitiveOrNull()?.booleanOrNull ?: (strVal == "true"))
        else -> cfg
    }
}
