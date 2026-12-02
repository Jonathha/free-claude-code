package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType

internal suspend fun WebAccountAuthManager.exchangeOpenAiGrant(
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("client_id", WebAccountAuthManager.OPENAI_OAUTH_CLIENT_ID)
                .add("code", code)
                .add("redirect_uri", redirectUri)
                .add("code_verifier", codeVerifier)
                .build()
            val req = Request.Builder()
                .url(WebAccountAuthManager.OPENAI_TOKEN_URL)
                .header("originator", WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR)
                .post(form)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Falha ao autenticar ChatGPT (HTTP ${resp.code}): ${raw.take(200)}")
                val obj = WireTranslators.parseObject(raw)
                saveOpenAiTokens(obj)
            }
        }.onFailure { err ->
            _authState.value = WebAuthState.Failed(err.message ?: "Falha na autenticação ChatGPT")
            logBuffer.warn("OpenAI-OAuth", err.message ?: "Auth error")
        }
    }
