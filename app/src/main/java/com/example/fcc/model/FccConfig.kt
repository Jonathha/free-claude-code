package com.example.fcc.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ReasoningPreference(val wireValue: String, val label: String) {
    @SerialName("inherit")
    INHERIT("inherit", "Herdar"),
    @SerialName("off")
    OFF("off", "Desligado"),
    @SerialName("client")
    CLIENT("client", "Do cliente"),
    @SerialName("low")
    LOW("low", "Baixo"),
    @SerialName("medium")
    MEDIUM("medium", "Médio"),
    @SerialName("high")
    HIGH("high", "Alto"),
    @SerialName("xhigh")
    XHIGH("xhigh", "Muito alto"),
    @SerialName("max")
    MAX("max", "Máximo");

    companion object {
        val rootOptions = entries.filter { it != INHERIT }
        val routeOptions = entries.toList()
        fun fromWire(value: String?): ReasoningPreference =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: INHERIT
    }
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    DARK("Escuro"),
    LIGHT("Claro"),
}

@Serializable
enum class MessagingPlatform(val wireValue: String, val label: String) {
    @SerialName("telegram")
    TELEGRAM("telegram", "Telegram"),
    @SerialName("discord")
    DISCORD("discord", "Discord"),
    @SerialName("none")
    NONE("none", "Desativado");

    companion object {
        fun fromWire(value: String?): MessagingPlatform =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: NONE
    }
}

@Serializable
data class ModelFallbackEntry(
    val model: String,
    val reasoning: ReasoningPreference = ReasoningPreference.INHERIT,
    @SerialName("api_key_number")
    val apiKeyNumber: Int = 1,
)

@Serializable
data class CustomProviderDef(
    @SerialName("provider_id")
    val providerId: String,
    @SerialName("display_name")
    val displayName: String,
    @SerialName("base_url")
    val baseUrl: String,
    @SerialName("api_keys")
    val apiKeys: List<String> = emptyList(),
    @SerialName("api_format")
    val apiFormat: String = "openai_chat",
    @SerialName("reasoning_format")
    val reasoningFormat: String = "provider_default",
    @SerialName("reasoning_history_format")
    val reasoningHistoryFormat: String = "reasoning_content",
    @SerialName("model_ids")
    val modelIds: List<String> = emptyList(),
)

@Serializable
data class FccConfig(
    // Model routing
    val model: String = DEFAULT_MODEL,
    val modelFable: String? = null,
    val modelOpus: String? = null,
    val modelSonnet: String? = null,
    val modelHaiku: String? = null,
    val modelFallbacks: List<ModelFallbackEntry> = emptyList(),

    // Reasoning
    val reasoningPolicy: ReasoningPreference = ReasoningPreference.CLIENT,
    val reasoningFable: ReasoningPreference = ReasoningPreference.INHERIT,
    val reasoningOpus: ReasoningPreference = ReasoningPreference.INHERIT,
    val reasoningSonnet: ReasoningPreference = ReasoningPreference.INHERIT,
    val reasoningHaiku: ReasoningPreference = ReasoningPreference.INHERIT,

    // Credentials: provider_id -> ordered list of API keys
    val providerApiKeys: Map<String, List<String>> = emptyMap(),
    // Custom base URLs (local providers, Azure OpenAI, Bedrock, Alibaba Cloud)
    val providerBaseUrls: Map<String, String> = emptyMap(),
    // Optional per-provider HTTP proxy URL
    val providerProxies: Map<String, String> = emptyMap(),
    // Extra provider settings (e.g. cloudflare_account_id, vertex_project_id, vertex_location, anthropic_workspace_id)
    val providerExtraSettings: Map<String, String> = emptyMap(),
    val customProviders: List<CustomProviderDef> = emptyList(),

    // Cached discovered models per provider_id
    val discoveredModels: Map<String, List<String>> = emptyMap(),

    // Runtime & Security (localhost + auth enabled by default on Android)
    val host: String = "127.0.0.1",
    val port: Int = 8082,
    val proxyAuthEnabled: Boolean = true,
    val proxyAuthToken: String = "freecc",
    val providerRateLimit: Int = 1,
    val providerRateWindow: Int = 2,
    val providerMaxConcurrency: Int = 2,
    val providerMaxAttempts: Int = 5,
    val httpReadTimeoutSec: Double = 120.0,
    val httpWriteTimeoutSec: Double = 30.0,
    val httpConnectTimeoutSec: Double = 30.0,

    // Web Tools
    val enableWebServerTools: Boolean = true,
    val webFetchAllowedSchemes: String = "http,https",
    val webFetchAllowPrivateNetworks: Boolean = false,

    // Messaging & Voice
    val messagingPlatform: MessagingPlatform = MessagingPlatform.NONE,
    val messagingRateLimit: Int = 1,
    val messagingRateWindow: Double = 1.0,
    val telegramBotToken: String = "",
    val allowedTelegramUserId: String = "",
    val telegramProxyUrl: String = "",
    val discordBotToken: String = "",
    val allowedDiscordChannels: String = "",
    val allowedDir: String = "",
    val voiceNoteEnabled: Boolean = true,
    val whisperDevice: String = "nvidia_nim",
    val whisperModel: String = "openai/whisper-large-v3",

    // Optional ChatGPT OAuth (Codex PKCE web login)
    val openaiAccessToken: String = "",
    val openaiRefreshToken: String = "",
    val openaiAccountId: String = "",
    val openaiEmail: String = "",
    val openaiExpiresAt: Long = 0L,

    // DeepSeek Web session (background WebView proxy)
    val deepseekWebToken: String = "",
    val deepseekWebLabel: String = "",

    // Diagnostics & UI
    val logLevel: String = "INFO",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val shizukuAutoManage: Boolean = true,
    val agentCustomization: String = "",
) {
    companion object {
        const val AGENT_CUSTOMIZATION_MAX_CHARS = 2_000
        const val DEFAULT_MODEL = "gemini/gemini-2.5-flash"
    }

    fun apiKeysFor(providerId: String): List<String> {
        if (providerId == "openai" && openaiAccessToken.isNotBlank()) {
            return listOf(openaiAccessToken)
        }
        if (providerId == "deepseek_web" && deepseekWebToken.isNotBlank()) {
            return listOf(deepseekWebToken)
        }
        val custom = customProviders.firstOrNull { it.providerId == providerId }
        if (custom != null) return custom.apiKeys.filter { it.isNotBlank() }
        val descriptor = ProviderCatalog.byId(providerId)
        val envKey = descriptor?.credentialEnv
        // Special shared key cases matching upstream settings.py:
        // opencode_zen & opencode_go share OPENCODE_API_KEY; zai & zai_api share ZAI_API_KEY
        val lookupId = when (providerId) {
            "opencode_go" -> if (providerApiKeys["opencode_go"].isNullOrEmpty()) "opencode_zen" else "opencode_go"
            "zai_api" -> if (providerApiKeys["zai_api"].isNullOrEmpty()) "zai" else "zai_api"
            else -> providerId
        }
        val direct = providerApiKeys[lookupId].orEmpty().filter { it.isNotBlank() }
        if (direct.isNotEmpty()) return direct
        if (envKey != null) {
            val bySharedEnv = ProviderCatalog.ALL
                .filter { it.credentialEnv == envKey }
                .firstNotNullOfOrNull { p -> providerApiKeys[p.providerId]?.takeIf { it.isNotEmpty() } }
            if (bySharedEnv != null) return bySharedEnv.filter { it.isNotBlank() }
        }
        return emptyList()
    }

    fun baseUrlFor(providerId: String): String {
        customProviders.firstOrNull { it.providerId == providerId }?.let { return it.baseUrl }
        val custom = providerBaseUrls[providerId]?.trim()?.takeIf { it.isNotEmpty() }
        return custom ?: ProviderCatalog.byId(providerId)?.defaultBaseUrl.orEmpty()
    }

    fun allModelRefs(): List<String> {
        val refs = linkedSetOf<String>()
        refs += model
        modelFable?.takeIf { it.isNotBlank() }?.let { refs += it }
        modelOpus?.takeIf { it.isNotBlank() }?.let { refs += it }
        modelSonnet?.takeIf { it.isNotBlank() }?.let { refs += it }
        modelHaiku?.takeIf { it.isNotBlank() }?.let { refs += it }
        modelFallbacks.forEach { if (it.model.isNotBlank()) refs += it.model }
        discoveredModels.forEach { (pid, models) ->
            models.forEach { m ->
                val full = if (m.startsWith("$pid/")) m else "$pid/$m"
                refs += full
            }
        }
        customProviders.forEach { cp ->
            cp.modelIds.forEach { m -> refs += "${cp.providerId}/$m" }
        }
        ProviderCatalog.recommendedSeedModels.forEach { refs += it }
        return refs.toList()
    }

    fun resolveRoute(requestedModel: String?): ResolvedRoute {
        val raw = requestedModel?.trim().orEmpty()
        val isNoThinking = raw.endsWith(":no_thinking") || raw.endsWith("(no thinking)")
        val clean = raw
            .removePrefix("fcc/")
            .removeSuffix(":no_thinking")
            .removeSuffix(" (no thinking)")
            .trim()

        val lower = clean.lowercase()
        val (selectedRef, routeEffort) = when {
            lower.isEmpty() || lower == "default" || clean == model -> model to reasoningPolicy
            lower.contains("fable") -> (modelFable?.takeIf { it.isNotBlank() } ?: model) to effectiveEffort(reasoningFable)
            lower.contains("opus") -> (modelOpus?.takeIf { it.isNotBlank() } ?: model) to effectiveEffort(reasoningOpus)
            lower.contains("sonnet") -> (modelSonnet?.takeIf { it.isNotBlank() } ?: model) to effectiveEffort(reasoningSonnet)
            lower.contains("haiku") -> (modelHaiku?.takeIf { it.isNotBlank() } ?: model) to effectiveEffort(reasoningHaiku)
            clean.contains("/") -> {
                val firstSlash = clean.indexOf('/')
                val prefix = clean.substring(0, firstSlash)
                if (ProviderCatalog.byId(prefix) != null || customProviders.any { it.providerId == prefix }) {
                    clean to reasoningPolicy
                } else {
                    model to reasoningPolicy
                }
            }
            else -> model to reasoningPolicy
        }

        val finalEffort = if (isNoThinking) ReasoningPreference.OFF else routeEffort
        val primary = ModelTarget.fromRef(selectedRef, finalEffort, apiKeyNumber = 1)
        val fallbacks = modelFallbacks
            .filter { it.model != selectedRef || it.apiKeyNumber > 1 }
            .map {
                val eff = if (it.reasoning == ReasoningPreference.INHERIT) finalEffort else it.reasoning
                ModelTarget.fromRef(it.model, eff, apiKeyNumber = it.apiKeyNumber.coerceAtLeast(1))
            }
        return ResolvedRoute(
            requestedModel = raw.ifBlank { model },
            primary = primary,
            fallbacks = fallbacks,
        )
    }

    private fun effectiveEffort(tierEffort: ReasoningPreference): ReasoningPreference =
        if (tierEffort == ReasoningPreference.INHERIT) reasoningPolicy else tierEffort
}

data class ModelTarget(
    val fullRef: String,
    val providerId: String,
    val modelId: String,
    val reasoning: ReasoningPreference,
    val apiKeyNumber: Int = 1,
) {
    companion object {
        fun fromRef(
            ref: String,
            reasoning: ReasoningPreference = ReasoningPreference.CLIENT,
            apiKeyNumber: Int = 1,
        ): ModelTarget {
            val trimmed = ref.trim()
            val idx = trimmed.indexOf('/')
            return if (idx > 0 && idx < trimmed.length - 1) {
                ModelTarget(
                    fullRef = trimmed,
                    providerId = trimmed.substring(0, idx),
                    modelId = trimmed.substring(idx + 1),
                    reasoning = reasoning,
                    apiKeyNumber = apiKeyNumber,
                )
            } else {
                ModelTarget(
                    fullRef = "nvidia_nim/$trimmed",
                    providerId = "nvidia_nim",
                    modelId = trimmed,
                    reasoning = reasoning,
                    apiKeyNumber = apiKeyNumber,
                )
            }
        }
    }
}

data class ResolvedRoute(
    val requestedModel: String,
    val primary: ModelTarget,
    val fallbacks: List<ModelTarget>,
)
