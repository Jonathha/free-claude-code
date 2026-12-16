package com.example.fcc.auth

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer

class WebAccountAuthManager(
    internal val configStore: SecureConfigStore,
    internal val providerClient: ProviderHttpClient,
    internal val logBuffer: ProxyLogBuffer,
) {
    internal val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    internal val _authState = MutableStateFlow<WebAuthState>(WebAuthState.Idle)
    val authState: StateFlow<WebAuthState> = _authState.asStateFlow()

    internal var callbackServer: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    @Volatile
    internal var activePkce: OpenAiPkceSession? = null

    fun resetAuthState() = resetAuthStateImpl()
    fun startOpenAiPkceSession(onCallbackUrl: ((String) -> Unit)? = null): OpenAiPkceSession =
        startOpenAiPkceSessionImpl(onCallbackUrl)
    fun stopCallbackServer() = stopCallbackServerImpl()
    suspend fun handleOpenAiCallbackUrl(url: String): Result<String> = handleOpenAiCallbackUrlImpl(url)
    suspend fun requestOpenAiDeviceCode(): Result<OpenAiDeviceCodeSession> = requestOpenAiDeviceCodeImpl()
    suspend fun pollOpenAiDeviceGrant(device: OpenAiDeviceCodeSession): Result<String> = pollOpenAiDeviceGrantImpl(device)
    suspend fun refreshOpenAiIfNeeded(force: Boolean = false): Boolean = refreshOpenAiIfNeededImpl(force)

    suspend fun connectGeminiWithKey(rawKey: String): Result<List<String>> = connectGeminiWithKeyImpl(rawKey)

    fun disconnectOpenAi() = disconnectOpenAiImpl()

    fun connectDeepSeekWeb(rawToken: String, accountLabel: String): Result<List<String>> =
        connectDeepSeekWebImpl(rawToken, accountLabel)

    fun disconnectDeepSeekWeb() = disconnectDeepSeekWebImpl()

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
