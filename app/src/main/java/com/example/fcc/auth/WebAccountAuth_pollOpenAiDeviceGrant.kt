package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal suspend fun WebAccountAuthManager.pollOpenAiDeviceGrantImpl(device: OpenAiDeviceCodeSession): Result<String> = withContext(Dispatchers.IO) {
        while ((System.currentTimeMillis() / 1000L) < device.expiresAtEpochSec) {
            val payload = buildJsonObject {
                put("device_auth_id", device.deviceAuthId)
                put("user_code", device.userCode)
            }
            val req = Request.Builder()
                .url(WebAccountAuthManager.OPENAI_DEVICE_TOKEN_URL)
                .header("originator", WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            val outcome = runCatching {
                http.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val obj = WireTranslators.parseObject(resp.body?.string().orEmpty())
                        val code = obj["authorization_code"]?.jsonPrimitiveOrNull()?.contentOrNull ?: ""
                        val verifier = obj["code_verifier"]?.jsonPrimitiveOrNull()?.contentOrNull ?: ""
                        if (code.isNotBlank() && verifier.isNotBlank()) {
                            return@use exchangeOpenAiGrant(code, WebAccountAuthManager.OPENAI_DEVICE_REDIRECT_URI, verifier)
                        }
                    } else if (resp.code !in setOf(403, 404)) {
                        return@use Result.failure<String>(IllegalStateException("Erro HTTP ${resp.code}"))
                    }
                    null
                }
            }
            val terminal = outcome.getOrNull()
            if (terminal != null) return@withContext terminal
            delay(device.intervalSec * 1000L)
        }
        Result.failure(IllegalStateException("Tempo limite excedido no login por código."))
    }
