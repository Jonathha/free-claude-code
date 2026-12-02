package com.example.fcc.auth

import android.util.Base64
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class OpenAiPkceSession(
    val authUrl: String,
    val redirectUri: String,
    val codeVerifier: String,
    val state: String,
)

data class OpenAiDeviceCodeSession(
    val verificationUrl: String,
    val userCode: String,
    val deviceAuthId: String,
    val intervalSec: Long,
    val expiresAtEpochSec: Long,
)

sealed interface WebAuthState {
    data object Idle : WebAuthState
    data class InProgress(val message: String) : WebAuthState
    data class Connected(val providerId: String, val accountLabel: String) : WebAuthState
    data class Failed(val message: String) : WebAuthState
}

class WebAccountAuthManager(
    private val configStore: SecureConfigStore,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _authState = MutableStateFlow<WebAuthState>(WebAuthState.Idle)
    val authState: StateFlow<WebAuthState> = _authState.asStateFlow()

    private var callbackServer: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    @Volatile
    private var activePkce: OpenAiPkceSession? = null

    fun resetAuthState() {
        _authState.value = WebAuthState.Idle
    }

    fun startOpenAiPkceSession(onCallbackUrl: ((String) -> Unit)? = null): OpenAiPkceSession {
        stopCallbackServer()
        val state = randomUrlSafe(24)
        val verifier = randomUrlSafe(48)
        val challenge = base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

        var chosenPort = 1455
        for (candidate in listOf(1455, 1457)) {
            val started = runCatching {
                val srv = embeddedServer(CIO, port = candidate, host = "127.0.0.1") {
                    routing {
                        get("/auth/callback") {
                            val code = call.request.queryParameters["code"].orEmpty()
                            val st = call.request.queryParameters["state"].orEmpty()
                            val err = call.request.queryParameters["error"]
                            val fullUrl = "http://localhost:$candidate/auth/callback?code=${urlEnc(code)}&state=${urlEnc(st)}" +
                                (err?.let { "&error=${urlEnc(it)}" } ?: "")
                            if (err != null) {
                                call.respondText(
                                    "<html><body style='font-family:sans-serif;padding:24px'><h2>Falha ao conectar</h2><p>$err</p></body></html>",
                                    ContentType.Text.Html,
                                    HttpStatusCode.BadRequest,
                                )
                            } else {
                                call.respondText(
                                    "<html><body style='font-family:sans-serif;padding:24px'><h2>ChatGPT conectado!</h2><p>Você já pode voltar para o Free Claude Code.</p></body></html>",
                                    ContentType.Text.Html,
                                    HttpStatusCode.OK,
                                )
                            }
                            onCallbackUrl?.invoke(fullUrl)
                        }
                    }
                }
                srv.start(wait = false)
                callbackServer = srv
                chosenPort = candidate
            }.isSuccess
            if (started) break
        }

        val redirectUri = "http://localhost:$chosenPort/auth/callback"
        val query = listOf(
            "response_type" to "code",
            "client_id" to OPENAI_OAUTH_CLIENT_ID,
            "redirect_uri" to redirectUri,
            "scope" to OPENAI_OAUTH_SCOPE,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to state,
            "id_token_add_organizations" to "true",
            "codex_cli_simplified_flow" to "true",
            "originator" to OPENAI_CODEX_ORIGINATOR,
        ).joinToString("&") { (k, v) -> "${urlEnc(k)}=${urlEnc(v)}" }

        val session = OpenAiPkceSession(
            authUrl = "$OPENAI_AUTH_ISSUER/oauth/authorize?$query",
            redirectUri = redirectUri,
            codeVerifier = verifier,
            state = state,
        )
        activePkce = session
        return session
    }

    fun stopCallbackServer() {
        val srv = callbackServer
        callbackServer = null
        runCatching { srv?.stop(150, 400) }
    }

    suspend fun handleOpenAiCallbackUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        val session = activePkce ?: return@withContext Result.failure(IllegalStateException("Sessão OAuth expirada."))
        val query = url.substringAfter('?', "")
        val params = query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8") to
                java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
        }.toMap()

        val err = params["error_description"] ?: params["error"]
        if (!err.isNullOrBlank()) {
            _authState.value = WebAuthState.Failed(err)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(err))
        }
        if (params["state"] != session.state) {
            val msg = "Estado OAuth inválido. Tente novamente."
            _authState.value = WebAuthState.Failed(msg)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(msg))
        }
        val code = params["code"].orEmpty()
        if (code.isBlank()) {
            val msg = "Código de autorização ausente."
            _authState.value = WebAuthState.Failed(msg)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _authState.value = WebAuthState.InProgress("Finalizando conexão com o ChatGPT...")
        val res = exchangeOpenAiGrant(code, session.redirectUri, session.codeVerifier)
        stopCallbackServer()
        res
    }

    suspend fun requestOpenAiDeviceCode(): Result<OpenAiDeviceCodeSession> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject { put("client_id", OPENAI_OAUTH_CLIENT_ID) }
            val req = Request.Builder()
                .url(OPENAI_DEVICE_USER_CODE_URL)
                .header("originator", OPENAI_CODEX_ORIGINATOR)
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
                    verificationUrl = OPENAI_DEVICE_VERIFICATION_URL,
                    userCode = userCode,
                    deviceAuthId = deviceAuthId,
                    intervalSec = interval,
                    expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + 900L,
                )
            }
        }
    }

    suspend fun pollOpenAiDeviceGrant(device: OpenAiDeviceCodeSession): Result<String> = withContext(Dispatchers.IO) {
        while ((System.currentTimeMillis() / 1000L) < device.expiresAtEpochSec) {
            val payload = buildJsonObject {
                put("device_auth_id", device.deviceAuthId)
                put("user_code", device.userCode)
            }
            val req = Request.Builder()
                .url(OPENAI_DEVICE_TOKEN_URL)
                .header("originator", OPENAI_CODEX_ORIGINATOR)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            val outcome = runCatching {
                http.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val obj = WireTranslators.parseObject(resp.body?.string().orEmpty())
                        val code = obj["authorization_code"]?.jsonPrimitiveOrNull()?.contentOrNull ?: ""
                        val verifier = obj["code_verifier"]?.jsonPrimitiveOrNull()?.contentOrNull ?: ""
                        if (code.isNotBlank() && verifier.isNotBlank()) {
                            return@use exchangeOpenAiGrant(code, OPENAI_DEVICE_REDIRECT_URI, verifier)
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

    private suspend fun exchangeOpenAiGrant(
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("client_id", OPENAI_OAUTH_CLIENT_ID)
                .add("code", code)
                .add("redirect_uri", redirectUri)
                .add("code_verifier", codeVerifier)
                .build()
            val req = Request.Builder()
                .url(OPENAI_TOKEN_URL)
                .header("originator", OPENAI_CODEX_ORIGINATOR)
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

    suspend fun refreshOpenAiIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        if (cfg.openaiRefreshToken.isBlank()) return@withContext cfg.openaiAccessToken.isNotBlank()
        val nowSec = System.currentTimeMillis() / 1000L
        if (!force && cfg.openaiExpiresAt > nowSec + 300L && cfg.openaiAccessToken.isNotBlank()) {
            return@withContext true
        }
        runCatching {
            val payload = buildJsonObject {
                put("grant_type", "refresh_token")
                put("client_id", OPENAI_OAUTH_CLIENT_ID)
                put("refresh_token", cfg.openaiRefreshToken)
            }
            val req = Request.Builder()
                .url(OPENAI_TOKEN_URL)
                .header("originator", OPENAI_CODEX_ORIGINATOR)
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

    private fun saveOpenAiTokens(obj: JsonObject, updateActiveModel: Boolean = true): String {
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

        val discovered = fetchCodexModels(access, accountId)
        val defaultCodexModel = discovered.firstOrNull { it.contains("codex") }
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

    private fun fetchCodexModels(accessToken: String, accountId: String): List<String> {
        return runCatching {
            val req = Request.Builder()
                .url("https://chatgpt.com/backend-api/codex/models?client_version=1.0.0")
                .header("Authorization", "Bearer $accessToken")
                .header("ChatGPT-Account-ID", accountId)
                .header("originator", OPENAI_CODEX_ORIGINATOR)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = WireTranslators.parseObject(resp.body?.string().orEmpty())
                val arr = root["models"] as? JsonArray ?: return emptyList()
                arr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    if (o["visibility"]?.jsonPrimitiveOrNull()?.contentOrNull != "list") return@mapNotNull null
                    o["slug"]?.jsonPrimitiveOrNull()?.contentOrNull
                }.distinct()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun connectGeminiWithKey(rawKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val clean = rawKey.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Cole uma chave válida do Google AI Studio."))
        }
        _authState.value = WebAuthState.InProgress("Validando conta Gemini...")
        val previousKeys = configStore.current().providerApiKeys["gemini"]
        configStore.update { cur ->
            val mergedKeys = (listOf(clean) + cur.apiKeysFor("gemini").filterNot { it == clean })
            cur.copy(
                providerApiKeys = cur.providerApiKeys + ("gemini" to mergedKeys),
            )
        }
        val modelsRes = providerClient.fetchModels("gemini")
        return@withContext if (modelsRes.isSuccess) {
            val models = modelsRes.getOrDefault(emptyList())
            val preferred = models.firstOrNull { it == "gemini-2.5-flash" }
                ?: models.firstOrNull { it.contains("2.5-flash") }
                ?: models.firstOrNull { it.contains("flash") }
                ?: "gemini-2.5-flash"
            configStore.update { cur ->
                cur.copy(
                    discoveredModels = if (models.isNotEmpty()) cur.discoveredModels + ("gemini" to models) else cur.discoveredModels,
                    model = "gemini/$preferred",
                )
            }
            _authState.value = WebAuthState.Connected("gemini", "Gemini ($preferred)")
            logBuffer.info("Gemini", "Conta Gemini conectada (${models.size} modelos)")
            Result.success(models)
        } else {
            configStore.update { cur ->
                val restored = if (previousKeys == null) {
                    cur.providerApiKeys - "gemini"
                } else {
                    cur.providerApiKeys + ("gemini" to previousKeys)
                }
                cur.copy(providerApiKeys = restored)
            }
            val err = modelsRes.exceptionOrNull()?.message ?: "Não foi possível validar a chave Gemini."
            _authState.value = WebAuthState.Failed(err)
            Result.failure(IllegalStateException(err))
        }
    }

    fun disconnectOpenAi() {
        stopCallbackServer()
        configStore.update { cur ->
            cur.copy(
                openaiAccessToken = "",
                openaiRefreshToken = "",
                openaiAccountId = "",
                openaiEmail = "",
                openaiExpiresAt = 0L,
            )
        }
        _authState.value = WebAuthState.Idle
        logBuffer.info("OpenAI-OAuth", "Conta ChatGPT desconectada")
    }

    fun connectDeepSeekWeb(rawToken: String, accountLabel: String): Result<List<String>> {
        val clean = rawToken.trim()
        if (clean.isBlank()) {
            val msg = "Sessão DeepSeek Web inválida."
            _authState.value = WebAuthState.Failed(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val models = listOf("deepseek-chat", "deepseek-reasoner")
        val label = accountLabel.trim().ifBlank { "Conta DeepSeek" }
        configStore.update { cur ->
            cur.copy(
                deepseekWebToken = clean,
                deepseekWebLabel = label,
                discoveredModels = cur.discoveredModels + ("deepseek_web" to models),
                model = "deepseek_web/deepseek-chat",
            )
        }
        _authState.value = WebAuthState.Connected("deepseek_web", label)
        logBuffer.info("DeepSeek-Web", "DeepSeek Web conectado ($label)")
        return Result.success(models)
    }

    fun disconnectDeepSeekWeb() {
        configStore.update { cur ->
            cur.copy(
                deepseekWebToken = "",
                deepseekWebLabel = "",
            )
        }
        _authState.value = WebAuthState.Idle
        logBuffer.info("DeepSeek-Web", "Conta DeepSeek Web desconectada")
    }

    private fun decodeJwtClaims(token: String): Map<String, kotlinx.serialization.json.JsonElement> {
        return runCatching {
            val part = token.split('.').getOrNull(1) ?: return emptyMap()
            val decoded = Base64.decode(part, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            WireTranslators.parseObject(String(decoded, Charsets.UTF_8))
        }.getOrDefault(emptyMap())
    }

    private fun randomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return base64Url(bytes)
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun urlEnc(s: String): String = URLEncoder.encode(s, "UTF-8")

    companion object {
        const val OPENAI_AUTH_ISSUER = "https://auth.openai.com"
        const val OPENAI_OAUTH_CLIENT_ID = "app_EMoamEEZ73f0CkXaXp7hrann"
        const val OPENAI_CODEX_ORIGINATOR = "codex_cli_rs"
        const val OPENAI_OAUTH_SCOPE =
            "openid profile email offline_access api.connectors.read api.connectors.invoke"
        const val OPENAI_TOKEN_URL = "$OPENAI_AUTH_ISSUER/oauth/token"
        const val OPENAI_DEVICE_USER_CODE_URL = "$OPENAI_AUTH_ISSUER/api/accounts/deviceauth/usercode"
        const val OPENAI_DEVICE_TOKEN_URL = "$OPENAI_AUTH_ISSUER/api/accounts/deviceauth/token"
        const val OPENAI_DEVICE_VERIFICATION_URL = "$OPENAI_AUTH_ISSUER/codex/device"
        const val OPENAI_DEVICE_REDIRECT_URI = "$OPENAI_AUTH_ISSUER/deviceauth/callback"
        const val GEMINI_AISTUDIO_KEY_URL = "https://aistudio.google.com/apikey"
        const val DEEPSEEK_WEB_URL = "https://chat.deepseek.com/"
    }
}
