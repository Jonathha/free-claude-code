package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import com.example.fcc.model.openAiPickerModelRefs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

internal fun WebAccountAuthManager.saveOpenAiTokens(obj: JsonObject, updateActiveModel: Boolean = true): String {
        val cur = configStore.current()
        val access = obj["access_token"]?.jsonPrimitiveOrNull()?.contentOrNull ?: cur.openaiAccessToken
        val refresh = obj["refresh_token"]?.jsonPrimitiveOrNull()?.contentOrNull ?: cur.openaiRefreshToken
        val idToken = obj["id_token"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (access.isBlank()) error("Token de acesso ausente na resposta da OpenAI.")

        val accessClaims = decodeJwtClaims(access)
        val idClaims = if (idToken.isNotBlank()) decodeJwtClaims(idToken) else emptyMap()
        val authMap = (accessClaims["https://api.openai.com/auth"] as? JsonObject)
            ?: (idClaims["https://api.openai.com/auth"] as? JsonObject)
        val accountId = authMap?.get("chatgpt_account_id")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: cur.openaiAccountId
        val profileMap = idClaims["https://api.openai.com/profile"] as? JsonObject
        val email = idClaims["email"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: profileMap?.get("email")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: cur.openaiEmail
        val expiresAt = accessClaims["exp"]?.jsonPrimitiveOrNull()?.longOrNull
            ?: ((System.currentTimeMillis() / 1000L) + 7 * 24 * 3600L)

        val discovered = fetchCodexModels(http, access, accountId)
        val compatible = openAiPickerModelRefs(discovered.map { if (it.startsWith("openai/")) it else "openai/$it" })
        val defaultCodexModel = compatible.firstOrNull()?.substringAfter('/')
            ?: discovered.firstOrNull { it.contains("codex") }
            ?: discovered.firstOrNull()
            ?: "gpt-5.3-codex"

        configStore.update { cfg ->
            val nextDiscovered = if (discovered.isNotEmpty()) {
                cfg.discoveredModels + ("openai" to discovered)
            } else {
                cfg.discoveredModels
            }
            cfg.copy(
                openaiAccessToken = access,
                openaiRefreshToken = refresh,
                openaiAccountId = accountId,
                openaiEmail = email,
                openaiExpiresAt = expiresAt,
                discoveredModels = nextDiscovered,
                model = if (updateActiveModel) "openai/$defaultCodexModel" else cfg.model,
            )
        }

        val label = email.ifBlank { "Conta ChatGPT" }
        _authState.value = WebAuthState.Connected("openai", label)
        logBuffer.info("OpenAI-OAuth", "ChatGPT conectado ($label)")
        return label
    }
