package com.example.fcc.proxy

import com.example.BuildConfig
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.UUID

class AdminApiController(
    private val configStore: SecureConfigStore,
    private val assetExtractor: AssetExtractor,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
    private val isServerRunning: () -> Boolean,
) {
    private val instanceId: String = UUID.randomUUID().toString()
    @Volatile
    private var catalogRevision: Long = 1L

    fun assetVersion(): String = BuildConfig.VERSION_NAME

    fun isLoopbackAddress(host: String?): Boolean {
        val h = host?.trim()?.lowercase().orEmpty()
        return h == "127.0.0.1" || h == "localhost" || h == "::1" || h == "0:0:0:0:0:0:0:1"
    }

    fun renderAdminHtml(): String? {
        val raw = assetExtractor.readAssetText("admin_static/index.html") ?: return null
        return raw.replace("__FCC_VERSION__", assetVersion())
    }

    fun readAsset(filename: String): Pair<ByteArray, String>? {
        val bytes = assetExtractor.readAdminStaticBytes(filename) ?: return null
        val contentType = when {
            filename.endsWith(".js") -> "text/javascript; charset=utf-8"
            filename.endsWith(".css") -> "text/css; charset=utf-8"
            filename.endsWith(".svg") -> "image/svg+xml"
            filename.endsWith(".png") -> "image/png"
            else -> "application/octet-stream"
        }
        return bytes to contentType
    }

    fun getStatusJson(): JsonObject {
        val cfg = configStore.current()
        val route = cfg.resolveRoute(cfg.model)
        val cached = buildJsonObject {
            cfg.discoveredModels.forEach { (pid, models) ->
                put(pid, JsonArray(models.sorted().map { JsonPrimitive(it) }))
            }
        }
        return buildJsonObject {
            put("status", if (isServerRunning()) "running" else "stopped")
            put("instance_id", instanceId)
            put("startup", buildJsonObject {
                put("generation_id", 1)
                put("catalog_revision", catalogRevision)
                put("catalog", "ready")
                put("catalog_file", "ready")
                put("providers", buildJsonObject {
                    ProviderCatalog.ALL.forEach { p ->
                        put(p.providerId, if (p.isConfigured(cfg)) "ready" else "idle")
                    }
                })
                put("code", buildJsonObject { put("state", "disabled") })
                put("messaging", buildJsonObject {
                    put("state", if (cfg.messagingPlatform == MessagingPlatform.NONE) "disabled" else "ready")
                })
                put("integrations", buildJsonObject {})
            })
            put("host", cfg.host)
            put("port", cfg.port)
            put("model", cfg.model)
            put("provider", route.primary.providerId)
            put("pending_fields", JsonArray(emptyList()))
            put("provider_status", providerStatusArray(cfg))
            put("cached_models", cached)
            put("proxy_auth_enabled", cfg.proxyAuthEnabled)
        }
    }

    fun getModelsJson(): JsonObject {
        val cfg = configStore.current()
        val refs = cfg.allModelRefs()
        return buildJsonObject {
            put("models", buildJsonArray {
                refs.forEach { ref ->
                    add(buildJsonObject {
                        put("value", ref)
                        put("label", ref)
                    })
                }
            })
        }
    }

    suspend fun refreshModelsJson(): JsonObject {
        val updated = providerClient.refreshAllConfiguredModels()
        catalogRevision++
        return buildJsonObject {
            put("ok", true)
            put("refreshed_providers", updated.size)
            put("models", getModelsJson()["models"] ?: JsonArray(emptyList()))
        }
    }

    suspend fun testProviderJson(providerId: String): JsonObject {
        val res = providerClient.testProvider(providerId)
        catalogRevision++
        return buildJsonObject {
            put("provider_id", res.providerId)
            put("ok", res.ok)
            put("message", res.message)
            put("model_count", res.models.size)
        }
    }

    fun getConfigJson(): JsonObject {
        val cfg = configStore.current()
        val fields = buildConfigFields(cfg)
        return buildJsonObject {
            put("sections", buildSections())
            put("fields", JsonArray(fields))
            put("paths", buildJsonObject {
                put("managed", "${assetExtractor.fccHomeDir.absolutePath}/secure_config")
            })
            put("provider_status", providerStatusArray(cfg))
            put("custom_providers", buildJsonArray {
                cfg.customProviders.forEach { cp ->
                    add(buildJsonObject {
                        put("provider_id", cp.providerId)
                        put("display_name", cp.displayName)
                        put("base_url", cp.baseUrl)
                        put("api_format", cp.apiFormat)
                        put("reasoning_format", cp.reasoningFormat)
                        put("reasoning_history_format", cp.reasoningHistoryFormat)
                        put("model_ids", JsonArray(cp.modelIds.map { JsonPrimitive(it) }))
                        put("api_keys", maskedKeyProjection("custom:${cp.providerId}", cp.apiKeys))
                    })
                }
            })
            put("revision", "rev_${catalogRevision}")
        }
    }

    fun applyConfigJson(payload: JsonObject): JsonObject {
        val values = (payload["values"] as? JsonObject) ?: JsonObject(emptyMap())
        val customMut = payload["custom_provider"] as? JsonObject
        val updated = configStore.update { cur ->
            var next = cur
            values.forEach { (k, v) -> next = applySingleField(next, k, v) }
            if (customMut != null) {
                next = applyCustomProviderMutation(next, customMut)
            }
            next
        }
        catalogRevision++
        logBuffer.info("AdminAPI", "Applied configuration update (${values.size} fields)")
        return buildJsonObject {
            put("ok", true)
            put("restart", buildJsonObject {
                put("required", false)
                put("automatic", false)
                put("fields", JsonArray(emptyList()))
                put("port", updated.port)
            })
            put("credential_checks", buildJsonObject {})
        }
    }

    private fun applySingleField(cfg: FccConfig, key: String, el: JsonElement): FccConfig {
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

        return when (key) {
            "MODEL" -> cfg.copy(model = strVal?.takeIf { it.isNotBlank() } ?: cfg.model)
            "MODEL_FABLE" -> cfg.copy(modelFable = strVal?.takeIf { it.isNotBlank() })
            "MODEL_OPUS" -> cfg.copy(modelOpus = strVal?.takeIf { it.isNotBlank() })
            "MODEL_SONNET" -> cfg.copy(modelSonnet = strVal?.takeIf { it.isNotBlank() })
            "MODEL_HAIKU" -> cfg.copy(modelHaiku = strVal?.takeIf { it.isNotBlank() })
            "MODEL_FALLBACKS" -> {
                val arr = when (el) {
                    is JsonArray -> el
                    else -> runCatching { WireTranslators.json.parseToJsonElement(strVal ?: "[]").jsonArray }.getOrNull()
                }
                val parsed = arr?.mapNotNull { item ->
                    val o = item as? JsonObject ?: return@mapNotNull null
                    val m = o["model"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
                    if (m.isEmpty()) return@mapNotNull null
                    ModelFallbackEntry(
                        model = m,
                        reasoning = ReasoningPreference.fromWire(o["reasoning"]?.jsonPrimitiveOrNull()?.contentOrNull),
                        apiKeyNumber = o["api_key_number"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1,
                    )
                }.orEmpty()
                cfg.copy(modelFallbacks = parsed)
            }
            "REASONING_POLICY" -> cfg.copy(reasoningPolicy = ReasoningPreference.fromWire(strVal))
            "REASONING_FABLE" -> cfg.copy(reasoningFable = ReasoningPreference.fromWire(strVal))
            "REASONING_OPUS" -> cfg.copy(reasoningOpus = ReasoningPreference.fromWire(strVal))
            "REASONING_SONNET" -> cfg.copy(reasoningSonnet = ReasoningPreference.fromWire(strVal))
            "REASONING_HAIKU" -> cfg.copy(reasoningHaiku = ReasoningPreference.fromWire(strVal))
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

    private fun applyCustomProviderMutation(cfg: FccConfig, mut: JsonObject): FccConfig {
        val action = mut["action"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return cfg
        val pid = mut["provider_id"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (pid.isBlank()) return cfg
        if (action == "delete") {
            return cfg.copy(customProviders = cfg.customProviders.filterNot { it.providerId == pid })
        }
        val def = CustomProviderDef(
            providerId = pid,
            displayName = mut["display_name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: pid,
            baseUrl = mut["base_url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty(),
            apiFormat = mut["api_format"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "openai_chat",
            modelIds = (mut["model_ids"] as? JsonArray)?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }.orEmpty(),
            apiKeys = (mut["api_keys"] as? JsonArray)?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }.orEmpty(),
        )
        return cfg.copy(customProviders = cfg.customProviders.filterNot { it.providerId == pid } + def)
    }

    private fun buildSections(): JsonArray = buildJsonArray {
        fun sec(id: String, label: String, desc: String, advanced: Boolean = false) = buildJsonObject {
            put("id", id); put("label", label); put("description", desc); put("advanced", advanced)
        }
        add(sec("runtime", "Runtime", "Local proxy binding, auth, rate limit, and concurrency"))
        add(sec("models", "Models & Reasoning", "Default, tier overrides, and fallback chain"))
        add(sec("web_tools", "Web Tools", "Web fetch permissions and URL schemes", advanced = true))
        add(sec("messaging", "Messaging", "Telegram and Discord bot configuration"))
        add(sec("voice", "Voice & Whisper", "Voice note transcription settings", advanced = true))
    }

    private fun buildConfigFields(cfg: FccConfig): List<JsonObject> {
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
                    put("value", maskedKeyProjection(env, keys))
                    put("configured", keys.isNotEmpty()); put("source", "managed_env")
                    put("locked", false); put("nullable", true); put("secret", true); put("advanced", false)
                    put("restart_required", false); put("session_sensitive", false)
                    put("options", JsonArray(emptyList())); put("description", "")
                }
            }
        }
        return list
    }

    private fun maskedKeyProjection(id: String, keys: List<String>): JsonObject = buildJsonObject {
        put("id", id)
        put("count", keys.size)
        put("items", buildJsonArray {
            keys.forEachIndexed { idx, _ ->
                add(buildJsonObject {
                    put("index", idx + 1)
                    put("masked", "********")
                })
            }
        })
    }

    private fun providerStatusArray(cfg: FccConfig): JsonArray = buildJsonArray {
        ProviderCatalog.ALL.forEach { p ->
            add(providerStatusObject(p, cfg))
        }
    }

    private fun providerStatusObject(p: ProviderDescriptor, cfg: FccConfig): JsonObject {
        val configured = p.isConfigured(cfg)
        val envList = listOfNotNull(p.credentialEnv)
        return buildJsonObject {
            put("provider_id", p.providerId)
            put("display_name", p.displayName)
            put("website_url", p.websiteUrl)
            put("logo", "providers/${p.logoFilename}")
            put("auth_kind", p.authKind.wireValue)
            put("status", if (configured) "configured" else "needs_setup")
            put("kind", if (p.isLocal) "local" else "hosted")
            put("settings_keys", JsonArray(envList.map { JsonPrimitive(it) }))
            put("missing_configuration_keys", if (configured) JsonArray(emptyList()) else JsonArray(envList.map { JsonPrimitive(it) }))
            if (p.credentialUrl != null) put("credential_url", p.credentialUrl)
        }
    }
}
