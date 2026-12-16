package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal suspend fun WebAccountAuthManager.refreshOpenAiIfNeededImpl(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        if (cfg.openaiRefreshToken.isBlank()) return@withContext cfg.openaiAccessToken.isNotBlank()
        val nowSec = System.currentTimeMillis() / 1000L
        if (!force && cfg.openaiExpiresAt > nowSec + 300L && cfg.openaiAccessToken.isNotBlank()) {
            return@withContext true
        }
        runCatching {
            val payload = buildJsonObject {
                put("grant_type", "refresh_token")
                put("client_id", WebAccountAuthManager.OPENAI_OAUTH_CLIENT_ID)
                put("refresh_token", cfg.openaiRefreshToken)
            }
            val req = Request.Builder()
                .url(WebAccountAuthManager.OPENAI_TOKEN_URL)
                .header("originator", WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val obj = WireTranslators.parseObject(resp.body?.string().orEmpty())
                saveOpenAiTokens(obj, updateActiveModel = false)
                true
            }
        }.getOrDefault(false)
    }
