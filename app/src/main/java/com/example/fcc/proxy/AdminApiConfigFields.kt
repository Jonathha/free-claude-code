package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAdminConfigFields(cfg: FccConfig): List<JsonObject> {
    val list = mutableListOf<JsonObject>()
    fun addText(key: String, label: String, section: String, value: String?, secret: Boolean = false, nullable: Boolean = false) {
        list += buildJsonObject {
            put("key", key); put("label", label); put("section", section); put("type", "text")
            if (value == null) put("value", JsonNull) else put("value", if (secret) "********" else value)
            put("configured", !value.isNullOrBlank())
            put("source", "managed_env"); put("locked", false); put("nullable", nullable)
            put("secret", secret); put("advanced", false); put("restart_required", false); put("session_sensitive", false)
            put("options", JsonArray(emptyList())); put("description", "")
        }
    }
    fun addBool(key: String, label: String, section: String, value: Boolean) {
        list += buildJsonObject {
            put("key", key); put("label", label); put("section", section); put("type", "boolean")
            put("value", value.toString()); put("configured", true); put("source", "managed_env")
            put("locked", false); put("nullable", false); put("secret", false); put("advanced", false)
            put("restart_required", false); put("session_sensitive", false)
            put("options", JsonArray(emptyList())); put("description", "")
        }
    }
    addText("PORT", "Proxy Port", "runtime", cfg.port.toString())
    addBool("PROXY_AUTH_ENABLED", "Proxy Auth Enabled", "runtime", cfg.proxyAuthEnabled)
    addText("PROXY_AUTH_TOKEN", "Proxy Auth Token", "runtime", cfg.proxyAuthToken, secret = true)
    addText("PROVIDER_RATE_LIMIT", "Provider Rate Limit", "runtime", cfg.providerRateLimit.toString())
    addText("PROVIDER_MAX_CONCURRENCY", "Max Concurrency", "runtime", cfg.providerMaxConcurrency.toString())
    addText("MODEL", "Default Model", "models", cfg.model)
    addText("MODEL_FABLE", "Fable Override", "models", cfg.modelFable, nullable = true)
    addText("MODEL_OPUS", "Opus Override", "models", cfg.modelOpus, nullable = true)
    addText("MODEL_SONNET", "Sonnet Override", "models", cfg.modelSonnet, nullable = true)
    addText("MODEL_HAIKU", "Haiku Override", "models", cfg.modelHaiku, nullable = true)
    addBool("ENABLE_WEB_SERVER_TOOLS", "Enable Web Tools", "web_tools", cfg.enableWebServerTools)
    addText("MESSAGING_PLATFORM", "Platform", "messaging", cfg.messagingPlatform.wireValue)
    addText("TELEGRAM_BOT_TOKEN", "Telegram Token", "messaging", cfg.telegramBotToken.ifBlank { null }, secret = true, nullable = true)
    addText("ALLOWED_TELEGRAM_USER_ID", "Telegram User ID", "messaging", cfg.allowedTelegramUserId.ifBlank { null }, nullable = true)
    addText("DISCORD_BOT_TOKEN", "Discord Token", "messaging", cfg.discordBotToken.ifBlank { null }, secret = true, nullable = true)
    addText("ALLOWED_DISCORD_CHANNELS", "Discord Channels", "messaging", cfg.allowedDiscordChannels.ifBlank { null }, nullable = true)
    addBool("VOICE_NOTE_ENABLED", "Voice Notes Enabled", "voice", cfg.voiceNoteEnabled)

    ProviderCatalog.ALL.forEach { p ->
        p.credentialEnv?.let { env ->
            val keys = cfg.apiKeysFor(p.providerId)
            list += buildJsonObject {
                put("key", env); put("label", "${p.displayName} API Keys"); put("section", "providers")
                put("type", "api_key_list")
                put("value", adminMaskedKeyProjection(env, keys))
                put("configured", keys.isNotEmpty()); put("source", "managed_env")
                put("locked", false); put("nullable", true); put("secret", true); put("advanced", false)
                put("restart_required", false); put("session_sensitive", false)
                put("options", JsonArray(emptyList())); put("description", "")
            }
        }
    }
    return list
}
