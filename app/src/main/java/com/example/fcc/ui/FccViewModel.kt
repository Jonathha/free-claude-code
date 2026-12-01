package com.example.fcc.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fcc.FccRuntime
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.OpenAiPkceSession
import com.example.fcc.auth.WebAuthState
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.config.ChatMessageRecord
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.messaging.BotRuntimeState
import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.model.ThemeMode
import com.example.fcc.proxy.ProviderCheckResult
import com.example.fcc.proxy.ProxyLogEntry
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.terminal.TerminalSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatUiMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val thinking: String = "",
    val modelLabel: String = "",
    val imagePath: String? = null,
    val imageMimeType: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
)

data class ChatConversationSummary(
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val messageCount: Int,
)

class FccViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = FccRuntime.get(application)

    private val chatHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val config: StateFlow<FccConfig> = runtime.configStore.config
    val serverState: StateFlow<ProxyServerState> = runtime.proxyServer.state
    val shizukuStatus: StateFlow<ShizukuStatus> = runtime.shizukuManager.status
    val logs: StateFlow<List<ProxyLogEntry>> = runtime.logBuffer.logs
    val botState: StateFlow<BotRuntimeState> = runtime.messagingManager.state
    val terminalSessions: StateFlow<List<TerminalSession>> = runtime.terminalEngine.sessions
    val activeTerminalSessionId: StateFlow<String> = runtime.terminalEngine.activeSessionId
    val webAuthState: StateFlow<WebAuthState> = runtime.webAuthManager.authState

    private val _providerCheckResults = MutableStateFlow<Map<String, ProviderCheckResult>>(emptyMap())
    val providerCheckResults: StateFlow<Map<String, ProviderCheckResult>> = _providerCheckResults.asStateFlow()

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _refreshingAllModels = MutableStateFlow(false)
    val refreshingAllModels: StateFlow<Boolean> = _refreshingAllModels.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _conversations = MutableStateFlow<List<ChatConversationRecord>>(emptyList())
    private val _conversationSummaries = MutableStateFlow<List<ChatConversationSummary>>(emptyList())
    val conversations: StateFlow<List<ChatConversationSummary>> = _conversationSummaries.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatUiMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatUiMessage>> = _chatMessages.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PreparedImageAttachment?>(null)
    val pendingAttachment: StateFlow<PreparedImageAttachment?> = _pendingAttachment.asStateFlow()

    private val _isPreparingImage = MutableStateFlow(false)
    val isPreparingImage: StateFlow<Boolean> = _isPreparingImage.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _openAiPkceSession = MutableStateFlow<OpenAiPkceSession?>(null)
    val openAiPkceSession: StateFlow<OpenAiPkceSession?> = _openAiPkceSession.asStateFlow()

    private val _openAiDeviceSession = MutableStateFlow<OpenAiDeviceCodeSession?>(null)
    val openAiDeviceSession: StateFlow<OpenAiDeviceCodeSession?> = _openAiDeviceSession.asStateFlow()

    private var chatJob: Job? = null
    private var activeCall: Call? = null
    private var devicePollJob: Job? = null

    init {
        loadChatHistory()
    }

    private fun loadChatHistory() {
        val snapshot = runtime.chatHistoryStore.load()
        _conversations.value = snapshot.conversations
        refreshSummaries()
        val activeId = snapshot.activeConversationId
            ?.takeIf { id -> snapshot.conversations.any { it.id == id } }
        if (activeId != null) {
            _activeConversationId.value = activeId
            val conv = snapshot.conversations.firstOrNull { it.id == activeId }
            _chatMessages.value = conv?.messages?.map { it.toUi() }.orEmpty()
        }
    }

    private fun refreshSummaries() {
        _conversationSummaries.value = _conversations.value
            .sortedByDescending { it.updatedAtMs }
            .map { conv ->
                ChatConversationSummary(
                    id = conv.id,
                    title = conv.title,
                    updatedAtMs = conv.updatedAtMs,
                    messageCount = conv.messages.size,
                )
            }
    }

    private fun persistActiveConversation(
        convId: String,
        messages: List<ChatUiMessage>,
        suggestedTitle: String? = null,
    ) {
        val existingList = _conversations.value.toMutableList()
        val idx = existingList.indexOfFirst { it.id == convId }
        val now = System.currentTimeMillis()
        val derivedTitle = suggestedTitle?.takeIf { it.isNotBlank() }
            ?: existingList.getOrNull(idx)?.title
            ?: deriveConversationTitle(messages)

        val record = ChatConversationRecord(
            id = convId,
            title = derivedTitle,
            updatedAtMs = now,
            messages = messages.map { it.toRecord() },
        )
        if (idx >= 0) {
            existingList[idx] = record
        } else {
            existingList.add(0, record)
        }
        _conversations.value = existingList
        refreshSummaries()
        val snapshot = ChatHistorySnapshot(
            activeConversationId = _activeConversationId.value,
            conversations = existingList,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    private fun deriveConversationTitle(messages: List<ChatUiMessage>): String {
        val firstUser = messages.firstOrNull { it.role == "user" }
        val raw = firstUser?.text?.trim().orEmpty()
        return when {
            raw.isNotBlank() -> raw.replace("\n", " ").take(42).let {
                if (raw.length > 42) "$it…" else it
            }
            firstUser?.imagePath != null -> "Imagem enviada"
            else -> "Nova conversa"
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun startServer() {
        runtime.startServer()
    }

    fun stopServer() {
        runtime.stopServer()
    }

    fun restartServer() {
        runtime.restartServer()
    }

    fun attachImageFromUri(uri: Uri?) {
        if (uri == null || _isPreparingImage.value) return
        _isPreparingImage.value = true
        viewModelScope.launch {
            val previousPath = _pendingAttachment.value?.localPath
            val res = withContext(Dispatchers.IO) {
                runtime.chatHistoryStore.prepareImageFromUri(uri)
            }
            _isPreparingImage.value = false
            res.onSuccess { prepared ->
                if (previousPath != null && previousPath != prepared.localPath) {
                    withContext(Dispatchers.IO) {
                        runtime.chatHistoryStore.deleteImageFile(previousPath)
                    }
                }
                _pendingAttachment.value = prepared
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Não foi possível carregar a imagem."
            }
        }
    }

    fun removePendingImage() {
        val prev = _pendingAttachment.value ?: return
        _pendingAttachment.value = null
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.deleteImageFile(prev.localPath)
        }
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        val attachment = _pendingAttachment.value
        if ((prompt.isEmpty() && attachment == null) || _isChatStreaming.value) return

        // Atomically consume pending attachment so double-tap or re-send cannot duplicate it
        _pendingAttachment.value = null

        val convId = _activeConversationId.value ?: UUID.randomUUID().toString().also {
            _activeConversationId.value = it
        }

        val cfg = config.value
        val activeModel = cfg.model
        val userMsg = ChatUiMessage(
            role = "user",
            text = prompt,
            imagePath = attachment?.localPath,
            imageMimeType = attachment?.mimeType,
        )
        val assistantId = UUID.randomUUID().toString()
        val placeholderAssistant = ChatUiMessage(
            id = assistantId,
            role = "assistant",
            text = "",
            modelLabel = activeModel.substringAfter('/'),
            isStreaming = true,
        )

        val historyBefore = _chatMessages.value.filterNot {
            it.isError || (it.role == "assistant" && it.text.isBlank())
        }
        val nextMessages = _chatMessages.value + userMsg + placeholderAssistant
        _chatMessages.value = nextMessages
        _isChatStreaming.value = true

        val title = deriveConversationTitle(nextMessages)
        persistActiveConversation(convId, nextMessages, title)

        chatJob = viewModelScope.launch {
            try {
                if (!runtime.proxyServer.isRunning()) {
                    runtime.startServer()
                    var waited = 0
                    while (!runtime.proxyServer.isRunning() && waited < 2500) {
                        delay(100)
                        waited += 100
                    }
                }

                val latestCfg = config.value
                val payloadMessages = withContext(Dispatchers.IO) {
                    buildJsonArray {
                        historyBefore.forEach { msg ->
                            add(buildApiMessageJson(msg, preloadedBase64 = null))
                        }
                        add(buildApiMessageJson(userMsg, preloadedBase64 = attachment?.base64Data))
                    }
                }

                val payload = buildJsonObject {
                    put("model", latestCfg.model)
                    put("max_tokens", 8192)
                    put("stream", true)
                    put("system", "Você é um assistente de IA prestativo. Responda de forma clara e direta no idioma do usuário.")
                    put("messages", payloadMessages)
                }

                val reqBuilder = Request.Builder()
                    .url("http://127.0.0.1:${latestCfg.port}/v1/messages")
                    .header("content-type", "application/json")
                    .header("anthropic-version", "2023-06-01")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))

                if (latestCfg.proxyAuthEnabled && latestCfg.proxyAuthToken.isNotBlank()) {
                    reqBuilder.header("x-api-key", latestCfg.proxyAuthToken)
                    reqBuilder.header("Authorization", "Bearer ${latestCfg.proxyAuthToken}")
                }

                val textBuf = StringBuilder()
                val thinkBuf = StringBuilder()

                withContext(Dispatchers.IO) {
                    val call = chatHttp.newCall(reqBuilder.build())
                    activeCall = call
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) {
                            val errBody = resp.body?.string().orEmpty()
                            val parsedErr = runCatching {
                                val obj = WireTranslators.parseObject(errBody)
                                (obj["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: obj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
                            }.getOrNull()
                            val readable = parsedErr?.takeIf { it.isNotBlank() }
                                ?: "Não foi possível obter resposta (HTTP ${resp.code}). Conecte sua conta ChatGPT ou Gemini."
                            updateAssistantMessage(convId, assistantId) {
                                it.copy(text = readable, isStreaming = false, isError = true)
                            }
                            return@withContext
                        }

                        val source = resp.body?.source()
                        if (source == null) {
                            updateAssistantMessage(convId, assistantId) {
                                it.copy(text = "Resposta vazia do servidor local.", isStreaming = false, isError = true)
                            }
                            return@withContext
                        }

                        var lastUiFlushMs = 0L
                        while (isActive && !source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data.isBlank() || data == "[DONE]") continue
                            val evt = runCatching { WireTranslators.parseObject(data) }.getOrNull() ?: continue
                            when (evt["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                                "content_block_delta" -> {
                                    val delta = evt["delta"] as? JsonObject ?: continue
                                    when (delta["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                                        "text_delta" -> {
                                            val chunk = delta["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                            if (chunk.isNotEmpty()) {
                                                textBuf.append(chunk)
                                                val now = System.currentTimeMillis()
                                                if (now - lastUiFlushMs >= 24L || textBuf.length <= 24) {
                                                    lastUiFlushMs = now
                                                    updateAssistantMessage(convId, assistantId) {
                                                        it.copy(text = textBuf.toString(), thinking = thinkBuf.toString())
                                                    }
                                                }
                                            }
                                        }
                                        "thinking_delta" -> {
                                            val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                            if (chunk.isNotEmpty()) {
                                                thinkBuf.append(chunk)
                                                val now = System.currentTimeMillis()
                                                if (now - lastUiFlushMs >= 40L) {
                                                    lastUiFlushMs = now
                                                    updateAssistantMessage(convId, assistantId) {
                                                        it.copy(thinking = thinkBuf.toString())
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                "error" -> {
                                    val errMsg = (evt["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
                                        ?: "Erro no streaming do provedor."
                                    updateAssistantMessage(convId, assistantId) {
                                        it.copy(text = errMsg, thinking = thinkBuf.toString(), isStreaming = false, isError = true)
                                    }
                                    return@withContext
                                }
                            }
                        }

                        val finalText = textBuf.toString().ifBlank { "(Sem conteúdo retornado)" }
                        updateAssistantMessage(convId, assistantId) {
                            it.copy(text = finalText, thinking = thinkBuf.toString(), isStreaming = false)
                        }
                    }
                }
            } catch (e: Exception) {
                val canceled = chatJob?.isCancelled == true
                updateAssistantMessage(convId, assistantId) { prev ->
                    if (canceled) {
                        prev.copy(
                            text = prev.text.ifBlank { "Geração interrompida." },
                            isStreaming = false,
                        )
                    } else {
                        prev.copy(
                            text = e.message ?: "Falha na conexão com o proxy local.",
                            isStreaming = false,
                            isError = true,
                        )
                    }
                }
            } finally {
                activeCall = null
                _isChatStreaming.value = false
                if (_activeConversationId.value == convId) {
                    persistActiveConversation(convId, _chatMessages.value)
                }
            }
        }
    }

    private fun buildApiMessageJson(msg: ChatUiMessage, preloadedBase64: String?): JsonObject {
        val imgPath = msg.imagePath
        if (msg.role == "user" && !imgPath.isNullOrBlank()) {
            val b64 = preloadedBase64 ?: runtime.chatHistoryStore.readImageBase64(imgPath)
            if (!b64.isNullOrBlank()) {
                val mime = msg.imageMimeType ?: "image/jpeg"
                val text = msg.text.ifBlank { "Descreva ou analise esta imagem." }
                return buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "image")
                            put("source", buildJsonObject {
                                put("type", "base64")
                                put("media_type", mime)
                                put("data", b64)
                            })
                        })
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", text)
                        })
                    })
                }
            }
        }
        return buildJsonObject {
            put("role", msg.role)
            put("content", msg.text)
        }
    }

    private fun updateAssistantMessage(
        convId: String,
        id: String,
        transform: (ChatUiMessage) -> ChatUiMessage,
    ) {
        if (_activeConversationId.value != convId) return
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == id) transform(msg) else msg
        }
    }

    fun stopChatGeneration() {
        runCatching { activeCall?.cancel() }
        chatJob?.cancel()
        _isChatStreaming.value = false
        val finalized = _chatMessages.value.map {
            if (it.isStreaming) it.copy(isStreaming = false, text = it.text.ifBlank { "Geração interrompida." }) else it
        }
        _chatMessages.value = finalized
        _activeConversationId.value?.let { convId ->
            persistActiveConversation(convId, finalized)
        }
    }

    fun startNewChat() {
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        _activeConversationId.value = null
        _chatMessages.value = emptyList()
        val snapshot = ChatHistorySnapshot(
            activeConversationId = null,
            conversations = _conversations.value,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        if (_isChatStreaming.value) stopChatGeneration()
        removePendingImage()
        val target = _conversations.value.firstOrNull { it.id == conversationId } ?: return
        _activeConversationId.value = target.id
        _chatMessages.value = target.messages.map { it.toUi() }
        val snapshot = ChatHistorySnapshot(
            activeConversationId = target.id,
            conversations = _conversations.value,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    fun deleteConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId && _isChatStreaming.value) {
            stopChatGeneration()
        }
        val removed = _conversations.value.firstOrNull { it.id == conversationId }
        val remaining = _conversations.value.filterNot { it.id == conversationId }
        _conversations.value = remaining
        refreshSummaries()

        if (_activeConversationId.value == conversationId) {
            val next = remaining.maxByOrNull { it.updatedAtMs }
            _activeConversationId.value = next?.id
            _chatMessages.value = next?.messages?.map { it.toUi() }.orEmpty()
        }

        val snapshot = ChatHistorySnapshot(
            activeConversationId = _activeConversationId.value,
            conversations = remaining,
        )
        viewModelScope.launch(Dispatchers.IO) {
            removed?.messages?.forEach { msg ->
                runtime.chatHistoryStore.deleteImageFile(msg.imagePath)
            }
            runtime.chatHistoryStore.save(snapshot)
        }
    }

    fun clearChat() {
        startNewChat()
    }

    private fun ChatUiMessage.toRecord(): ChatMessageRecord = ChatMessageRecord(
        id = id,
        role = role,
        text = text,
        thinking = thinking,
        modelLabel = modelLabel,
        imagePath = imagePath,
        imageMimeType = imageMimeType,
        isStreaming = false,
        isError = isError,
    )

    private fun ChatMessageRecord.toUi(): ChatUiMessage = ChatUiMessage(
        id = id,
        role = role,
        text = text,
        thinking = thinking,
        modelLabel = modelLabel,
        imagePath = imagePath,
        imageMimeType = imageMimeType,
        isStreaming = false,
        isError = isError,
    )

    // --- Web Proxy Account Auth (ChatGPT / Gemini) ---

    fun startOpenAiWebLogin() {
        runtime.webAuthManager.resetAuthState()
        _openAiDeviceSession.value = null
        val session = runtime.webAuthManager.startOpenAiPkceSession { callbackUrl ->
            handleOpenAiCallbackUrl(callbackUrl)
        }
        _openAiPkceSession.value = session
    }

    fun handleOpenAiCallbackUrl(url: String) {
        viewModelScope.launch {
            val res = runtime.webAuthManager.handleOpenAiCallbackUrl(url)
            res.onSuccess { label ->
                _openAiPkceSession.value = null
                _statusBanner.value = "ChatGPT conectado: $label"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Falha ao conectar ChatGPT."
            }
        }
    }

    fun requestOpenAiDeviceCode() {
        devicePollJob?.cancel()
        runtime.webAuthManager.resetAuthState()
        viewModelScope.launch {
            val res = runtime.webAuthManager.requestOpenAiDeviceCode()
            res.onSuccess { session ->
                _openAiDeviceSession.value = session
                devicePollJob = launch {
                    val outcome = runtime.webAuthManager.pollOpenAiDeviceGrant(session)
                    outcome.onSuccess { label ->
                        _openAiDeviceSession.value = null
                        _openAiPkceSession.value = null
                        _statusBanner.value = "ChatGPT conectado: $label"
                    }.onFailure { err ->
                        _statusBanner.value = err.message ?: "Código expirado."
                    }
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Erro ao gerar código de dispositivo."
            }
        }
    }

    fun connectGeminiWithKey(rawKey: String) {
        viewModelScope.launch {
            val res = runtime.webAuthManager.connectGeminiWithKey(rawKey)
            res.onSuccess { models ->
                _statusBanner.value = "Gemini conectado (${models.size} modelos disponíveis)"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Chave Gemini inválida."
            }
        }
    }

    fun disconnectOpenAi() {
        runtime.webAuthManager.disconnectOpenAi()
        _statusBanner.value = "Conta ChatGPT desconectada"
    }

    fun resetWebAuth() {
        devicePollJob?.cancel()
        runtime.webAuthManager.stopCallbackServer()
        runtime.webAuthManager.resetAuthState()
        _openAiPkceSession.value = null
        _openAiDeviceSession.value = null
    }

    // --- Existing Server / Shizuku / Config Controls ---

    fun refreshShizuku() {
        runtime.shizukuManager.refreshStatus()
    }

    fun requestShizukuPermission() {
        val ok = runtime.shizukuManager.requestPermission()
        if (!ok) {
            _statusBanner.value = "Shizuku ainda não está ativo. Ative via ADB ou abra o app Shizuku."
        }
    }

    fun openShizukuApp(): Boolean = runtime.shizukuManager.openShizukuApp()

    fun updateProviderCredentials(
        providerId: String,
        apiKeys: List<String>,
        baseUrl: String?,
        proxyUrl: String?,
        extraFieldKey: String? = null,
        extraFieldValue: String? = null,
    ) {
        runtime.configStore.update { cur ->
            val nextKeys = if (apiKeys.isEmpty()) {
                cur.providerApiKeys - providerId
            } else {
                cur.providerApiKeys + (providerId to apiKeys)
            }
            val nextBase = if (baseUrl.isNullOrBlank()) {
                cur.providerBaseUrls - providerId
            } else {
                cur.providerBaseUrls + (providerId to baseUrl.trim())
            }
            val nextProxy = if (proxyUrl.isNullOrBlank()) {
                cur.providerProxies - providerId
            } else {
                cur.providerProxies + (providerId to proxyUrl.trim())
            }
            val nextExtra = if (extraFieldKey != null) {
                if (extraFieldValue.isNullOrBlank()) cur.providerExtraSettings - extraFieldKey
                else cur.providerExtraSettings + (extraFieldKey to extraFieldValue.trim())
            } else {
                cur.providerExtraSettings
            }
            cur.copy(
                providerApiKeys = nextKeys,
                providerBaseUrls = nextBase,
                providerProxies = nextProxy,
                providerExtraSettings = nextExtra,
            )
        }
        runtime.logBuffer.info("Config", "Credenciais salvas para $providerId (${apiKeys.size} chave(s))")
    }

    fun upsertCustomProvider(def: CustomProviderDef) {
        runtime.configStore.update { cur ->
            val filtered = cur.customProviders.filterNot { it.providerId == def.providerId }
            cur.copy(customProviders = filtered + def)
        }
        runtime.logBuffer.info("Config", "Provedor customizado salvo: ${def.providerId}")
    }

    fun deleteCustomProvider(providerId: String) {
        runtime.configStore.update { cur ->
            cur.copy(customProviders = cur.customProviders.filterNot { it.providerId == providerId })
        }
        runtime.logBuffer.info("Config", "Provedor customizado removido: $providerId")
    }

    fun testProvider(providerId: String) {
        viewModelScope.launch {
            _testingProviderId.value = providerId
            val result = runtime.providerClient.testProvider(providerId)
            _providerCheckResults.value = _providerCheckResults.value + (providerId to result)
            _testingProviderId.value = null
            _statusBanner.value = "${providerId}: ${result.message}"
        }
    }

    fun refreshAllModels() {
        viewModelScope.launch {
            _refreshingAllModels.value = true
            val map = runtime.providerClient.refreshAllConfiguredModels()
            _refreshingAllModels.value = false
            _statusBanner.value = "Modelos atualizados de ${map.size} provedor(es)"
        }
    }

    fun updateRuntimeSettings(
        port: Int,
        authEnabled: Boolean,
        authToken: String,
        rateLimit: Int,
        rateWindow: Int,
        maxConcurrency: Int,
        maxAttempts: Int,
        readTimeoutSec: Double,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                port = port.coerceIn(1024, 65535),
                proxyAuthEnabled = authEnabled,
                proxyAuthToken = authToken,
                providerRateLimit = rateLimit.coerceIn(0, 1000),
                providerRateWindow = rateWindow.coerceIn(1, 3600),
                providerMaxConcurrency = maxConcurrency.coerceIn(1, 32),
                providerMaxAttempts = maxAttempts.coerceIn(1, 10),
                httpReadTimeoutSec = readTimeoutSec.coerceIn(5.0, 600.0),
            )
        }
        _statusBanner.value = "Configurações do proxy salvas"
    }

    fun updateModelRouting(
        defaultModel: String,
        fableModel: String?,
        opusModel: String?,
        sonnetModel: String?,
        haikuModel: String?,
        reasoningPolicy: ReasoningPreference,
        reasoningFable: ReasoningPreference,
        reasoningOpus: ReasoningPreference,
        reasoningSonnet: ReasoningPreference,
        reasoningHaiku: ReasoningPreference,
        fallbacks: List<ModelFallbackEntry>,
        enableWebTools: Boolean,
        allowPrivateNet: Boolean,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                model = defaultModel.trim().ifBlank { cur.model },
                modelFable = fableModel?.trim()?.takeIf { it.isNotEmpty() },
                modelOpus = opusModel?.trim()?.takeIf { it.isNotEmpty() },
                modelSonnet = sonnetModel?.trim()?.takeIf { it.isNotEmpty() },
                modelHaiku = haikuModel?.trim()?.takeIf { it.isNotEmpty() },
                reasoningPolicy = reasoningPolicy,
                reasoningFable = reasoningFable,
                reasoningOpus = reasoningOpus,
                reasoningSonnet = reasoningSonnet,
                reasoningHaiku = reasoningHaiku,
                modelFallbacks = fallbacks,
                enableWebServerTools = enableWebTools,
                webFetchAllowPrivateNetworks = allowPrivateNet,
            )
        }
        runtime.logBuffer.info("Models", "Roteamento atualizado -> $defaultModel")
        _statusBanner.value = "Configuração de modelos salva"
    }

    fun quickSelectModelAndEffort(modelRef: String, effort: ReasoningPreference) {
        runtime.configStore.update { cur ->
            cur.copy(
                model = modelRef.trim().ifBlank { cur.model },
                reasoningPolicy = effort,
            )
        }
        runtime.logBuffer.info("Models", "Modelo ativo trocado para $modelRef (effort=${effort.wireValue})")
        _statusBanner.value = "Modelo ativo: ${modelRef.substringAfter('/')} (${effort.label})"
    }

    fun updateMessagingConfig(
        platform: MessagingPlatform,
        telegramToken: String,
        allowedTelegramUserId: String,
        telegramProxyUrl: String,
        discordToken: String,
        allowedDiscordChannels: String,
        rateLimit: Int,
        rateWindow: Double,
        voiceEnabled: Boolean,
        whisperDevice: String,
        whisperModel: String,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                messagingPlatform = platform,
                telegramBotToken = telegramToken.trim(),
                allowedTelegramUserId = allowedTelegramUserId.trim(),
                telegramProxyUrl = telegramProxyUrl.trim(),
                discordBotToken = discordToken.trim(),
                allowedDiscordChannels = allowedDiscordChannels.trim(),
                messagingRateLimit = rateLimit.coerceIn(1, 100),
                messagingRateWindow = rateWindow.coerceIn(0.5, 60.0),
                voiceNoteEnabled = voiceEnabled,
                whisperDevice = whisperDevice.trim().ifBlank { "nvidia_nim" },
                whisperModel = whisperModel.trim().ifBlank { "openai/whisper-large-v3" },
            )
        }
        _statusBanner.value = "Configurações de mensagens salvas"
    }

    fun startMessagingBot() {
        runtime.messagingManager.startIfConfigured()
    }

    fun stopMessagingBot() {
        runtime.messagingManager.stop()
    }

    fun setThemeMode(mode: ThemeMode) {
        runtime.configStore.update { it.copy(themeMode = mode) }
    }

    fun clearLogs() {
        runtime.logBuffer.clear()
    }

    fun submitTerminalCommand(input: String) {
        runtime.terminalEngine.submitInput(input)
    }

    fun newTerminalSession() {
        runtime.terminalEngine.newSession()
    }

    fun selectTerminalSession(id: String) {
        runtime.terminalEngine.selectSession(id)
    }

    fun closeTerminalSession(id: String) {
        runtime.terminalEngine.closeSession(id)
    }

    fun clearTerminal() {
        runtime.terminalEngine.clearActiveSession()
    }

    fun readAssetText(relPath: String): String =
        runtime.assetExtractor.readAssetText(relPath).orEmpty()

    override fun onCleared() {
        super.onCleared()
        devicePollJob?.cancel()
        runtime.webAuthManager.stopCallbackServer()
    }
}
