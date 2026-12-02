package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal suspend fun WebAccountAuthManager.requestOpenAiDeviceCodeImpl(): Result<OpenAiDeviceCodeSession> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject { put("client_id", WebAccountAuthManager.OPENAI_OAUTH_CLIENT_ID) }
            val req = Request.Builder()
                .url(WebAccountAuthManager.OPENAI_DEVICE_USER_CODE_URL)
                .header("originator", WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Erro HTTP ${resp.code} ao gerar código.")
                val obj = WireTranslators.parseObject(raw)
                val deviceAuthId = obj["device_auth_id"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: error("Resposta inválida do servidor OpenAI.")
                val userCode = obj["user_code"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: obj["usercode"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: error("Código de usuário ausente.")
                val interval = obj["interval"]?.jsonPrimitiveOrNull()?.contentOrNull?.toLongOrNull()?.coerceAtLeast(2L) ?: 5L
                OpenAiDeviceCodeSession(
                    verificationUrl = WebAccountAuthManager.OPENAI_DEVICE_VERIFICATION_URL,
                    userCode = userCode,
                    deviceAuthId = deviceAuthId,
                    intervalSec = interval,
                    expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + 900L,
                )
            }
        }
    }
