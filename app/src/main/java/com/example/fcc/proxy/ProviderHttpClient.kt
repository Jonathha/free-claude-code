package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ResolvedRoute
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

sealed interface ProxyDispatchResult {
    data class JsonSuccess(
        val statusCode: Int,
        val body: JsonObject,
        val providerId: String,
        val modelId: String,
    ) : ProxyDispatchResult

    data class SseSuccess(
        val providerId: String,
        val modelId: String,
        val writeSse: suspend (emitLine: suspend (String) -> Unit) -> Unit,
    ) : ProxyDispatchResult

    data class Failure(
        val statusCode: Int,
        val message: String,
    ) : ProxyDispatchResult
}

data class ProviderCheckResult(
    val providerId: String,
    val ok: Boolean,
    val message: String,
    val models: List<String> = emptyList(),
)

enum class ClientWireFormat {
    ANTHROPIC_MESSAGES,
    OPENAI_CHAT,
    OPENAI_RESPONSES,
    GEMINI_NATIVE,
}

class ProviderHttpClient(
    private val configStore: SecureConfigStore,
    private val logBuffer: ProxyLogBuffer,
) {
    private val rateMutex = Mutex()
    private val windowTimestamps = mutableMapOf<String, ArrayDeque<Long>>()
    private val concurrencyLock = Any()
    @Volatile
    private var cachedConcurrencyLimit: Int = -1
    @Volatile
    private var semaphore: Semaphore = Semaphore(2)

    val totalRequests = AtomicLong(0L)
    val failedRequests = AtomicLong(0L)

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var onBeforeOpenAiCodexAttempt: (suspend () -> Unit)? = null

    private fun buildClient(cfg: FccConfig, providerId: String? = null): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout((cfg.httpConnectTimeoutSec * 1000).toLong().coerceAtLeast(1000L), TimeUnit.MILLISECONDS)
            .readTimeout((cfg.httpReadTimeoutSec * 1000).toLong().coerceAtLeast(5000L), TimeUnit.MILLISECONDS)
            .writeTimeout((cfg.httpWriteTimeoutSec * 1000).toLong().coerceAtLeast(5000L), TimeUnit.MILLISECONDS)

        val proxyUrl = providerId?.let { cfg.providerProxies[it] }?.trim().orEmpty()
        if (proxyUrl.isNotEmpty()) {
            runCatching {
                val uri = URI(proxyUrl)
                if (!uri.host.isNullOrBlank() && uri.port > 0) {
                    val pType = if (uri.scheme?.startsWith("socks") == true) Proxy.Type.SOCKS else Proxy.Type.HTTP
                    builder.proxy(Proxy(pType, InetSocketAddress(uri.host, uri.port)))
                }
            }
        }
        return builder.build()
    }

    private fun semaphoreFor(cfg: FccConfig): Semaphore {
        val target = cfg.providerMaxConcurrency.coerceIn(1, 32)
        synchronized(concurrencyLock) {
            if (cachedConcurrencyLimit != target) {
                cachedConcurrencyLimit = target
                semaphore = Semaphore(target)
            }
            return semaphore
        }
    }

    private suspend fun acquireRateSlot(cfg: FccConfig, providerId: String) {
        val limit = cfg.providerRateLimit.coerceAtLeast(0)
        val windowMs = cfg.providerRateWindow.coerceAtLeast(1) * 1000L
        if (limit <= 0) return
        while (true) {
            var sleepMs = 0L
            rateMutex.withLock {
                val now = System.currentTimeMillis()
                val queue = windowTimestamps.getOrPut(providerId) { ArrayDeque() }
                while (queue.isNotEmpty() && now - queue.first() >= windowMs) {
                    queue.removeFirst()
                }
                if (queue.size < limit) {
                    queue.addLast(now)
                } else {
                    sleepMs = (windowMs - (now - queue.first())).coerceAtLeast(50L)
                }
            }
            if (sleepMs == 0L) return
            delay(sleepMs)
        }
    }

    suspend fun dispatch(
        clientFormat: ClientWireFormat,
        requestJson: JsonObject,
        route: ResolvedRoute,
        stream: Boolean,
    ): ProxyDispatchResult {
        totalRequests.incrementAndGet()
        val cfg = configStore.current()
        val targets = listOf(route.primary) + route.fallbacks
        var lastStatus = 502
        var lastMessage = "No configured API key for ${route.primary.providerId}."

        for ((targetIdx, target) in targets.withIndex()) {
            val keys = resolveOrderedKeys(cfg, target)
            if (keys.isEmpty()) {
                lastStatus = 401
                lastMessage = "Missing credential for ${target.providerId}. Configure an API key in Providers."
                logBuffer.warn("Proxy", lastMessage)
                continue
            }

            for ((keyIdx, apiKey) in keys.withIndex()) {
                val maxAttempts = cfg.providerMaxAttempts.coerceIn(1, 8)
                for (attempt in 1..maxAttempts) {
                    val outcome = trySingleAttempt(
                        cfg = cfg,
                        clientFormat = clientFormat,
                        requestJson = requestJson,
                        requestedModel = route.requestedModel,
                        target = target,
                        apiKey = apiKey,
                        stream = stream,
                    )
                    when (outcome) {
                        is AttemptResult.Success -> {
                            lastError = null
                            return outcome.result
                        }
                        is AttemptResult.HttpError -> {
                            lastStatus = outcome.code
                            lastMessage = outcome.message
                            logBuffer.warn(
                                "Proxy",
                                "${target.fullRef} (key #${keyIdx + 1}, attempt $attempt/$maxAttempts) HTTP ${outcome.code}: ${outcome.message}"
                            )
                            val retryable = outcome.code == 429 || outcome.code >= 500 || outcome.code == 408
                            if (retryable && attempt < maxAttempts) {
                                delay((400L * attempt).coerceAtMost(3000L))
                                continue
                            }
                            if (outcome.code == 401 || outcome.code == 403 || outcome.code == 429) {
                                break // try next key or fallback model
                            }
                            break
                        }
                        is AttemptResult.NetworkError -> {
                            lastStatus = 502
                            lastMessage = outcome.message
                            logBuffer.warn(
                                "Proxy",
                                "${target.fullRef} network error (attempt $attempt/$maxAttempts): ${outcome.message}"
                            )
                            if (attempt < maxAttempts) {
                                delay((350L * attempt).coerceAtMost(2500L))
                            }
                        }
                    }
                }
            }
            if (targetIdx < targets.lastIndex) {
                logBuffer.info("Proxy", "Falling back from ${target.fullRef} -> ${targets[targetIdx + 1].fullRef}")
            }
        }

        failedRequests.incrementAndGet()
        lastError = lastMessage
        return ProxyDispatchResult.Failure(lastStatus, lastMessage)
    }

    private fun resolveOrderedKeys(cfg: FccConfig, target: ModelTarget): List<String> {
        val desc = ProviderCatalog.byId(target.providerId)
        if (desc?.staticCredential != null) return listOf(desc.staticCredential)
        val keys = cfg.apiKeysFor(target.providerId)
        if (keys.isEmpty()) return emptyList()
        val preferredIdx = (target.apiKeyNumber - 1).coerceIn(0, keys.lastIndex)
        if (preferredIdx == 0) return keys
        return buildList {
            add(keys[preferredIdx])
            keys.forEachIndexed { idx, k -> if (idx != preferredIdx) add(k) }
        }
    }

    private sealed interface AttemptResult {
        data class Success(val result: ProxyDispatchResult) : AttemptResult
        data class HttpError(val code: Int, val message: String) : AttemptResult
        data class NetworkError(val message: String) : AttemptResult
    }

    private suspend fun trySingleAttempt(
        cfg: FccConfig,
        clientFormat: ClientWireFormat,
        requestJson: JsonObject,
        requestedModel: String,
        target: ModelTarget,
        apiKey: String,
        stream: Boolean,
    ): AttemptResult = semaphoreFor(cfg).withPermit {
        acquireRateSlot(cfg, target.providerId)
        val format = resolveApiFormat(cfg, target.providerId)
        if (format == ProviderApiFormat.OPENAI_CODEX) {
            onBeforeOpenAiCodexAttempt?.invoke()
        }
        val latestCfg = if (format == ProviderApiFormat.OPENAI_CODEX) configStore.current() else cfg
        val effectiveKey = if (format == ProviderApiFormat.OPENAI_CODEX) {
            latestCfg.openaiAccessToken.ifBlank { apiKey }
        } else {
            apiKey
        }
        val baseUrl = resolveBaseUrl(latestCfg, target.providerId)
        if (baseUrl.isBlank()) {
            return AttemptResult.HttpError(400, "Base URL is empty for provider ${target.providerId}")
        }

        val httpRequest = buildUpstreamRequest(
            cfg = latestCfg,
            format = format,
            baseUrl = baseUrl,
            clientFormat = clientFormat,
            requestJson = requestJson,
            target = target,
            apiKey = effectiveKey,
            stream = stream,
        ) ?: return AttemptResult.HttpError(400, "Missing provider configuration for ${target.providerId}")

        val client = buildClient(cfg, target.providerId)
        return withContext(Dispatchers.IO) {
            try {
                val response = client.newCall(httpRequest).execute()
                if (!response.isSuccessful) {
                    val errText = response.body?.string().orEmpty().take(500)
                    response.close()
                    return@withContext AttemptResult.HttpError(
                        response.code,
                        errText.ifBlank { response.message },
                    )
                }

                if (!stream) {
                    val rawBody = response.body?.string().orEmpty()
                    response.close()
                    val converted = convertNonStreamingResponse(
                        clientFormat = clientFormat,
                        upstreamFormat = format,
                        rawBody = rawBody,
                        requestedModel = requestedModel,
                    )
                    return@withContext AttemptResult.Success(
                        ProxyDispatchResult.JsonSuccess(200, converted, target.providerId, target.modelId)
                    )
                }

                AttemptResult.Success(
                    ProxyDispatchResult.SseSuccess(target.providerId, target.modelId) { emitLine ->
                        streamRelay(
                            response = response,
                            clientFormat = clientFormat,
                            upstreamFormat = format,
                            requestedModel = requestedModel,
                            emitLine = emitLine,
                        )
                    }
                )
            } catch (e: IOException) {
                AttemptResult.NetworkError(e.message ?: "Network I/O error")
            } catch (e: Exception) {
                AttemptResult.NetworkError(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun resolveApiFormat(cfg: FccConfig, providerId: String): ProviderApiFormat {
        cfg.customProviders.firstOrNull { it.providerId == providerId }?.let { custom ->
            return when (custom.apiFormat.lowercase()) {
                "anthropic", "anthropic_messages" -> ProviderApiFormat.ANTHROPIC_MESSAGES
                "gemini" -> ProviderApiFormat.GEMINI_NATIVE
                else -> ProviderApiFormat.OPENAI_CHAT
            }
        }
        return ProviderCatalog.byId(providerId)?.apiFormat ?: ProviderApiFormat.OPENAI_CHAT
    }

    private fun resolveBaseUrl(cfg: FccConfig, providerId: String): String {
        val raw = cfg.baseUrlFor(providerId).trimEnd('/')
        return if (providerId == "ollama" && !raw.endsWith("/v1")) "$raw/v1" else raw
    }

    private fun buildUpstreamRequest(
        cfg: FccConfig,
        format: ProviderApiFormat,
        baseUrl: String,
        clientFormat: ClientWireFormat,
        requestJson: JsonObject,
        target: ModelTarget,
        apiKey: String,
        stream: Boolean,
    ): Request? {
        val mediaJson = "application/json; charset=utf-8".toMediaType()
        val sourceAsAnthropic: JsonObject = when (clientFormat) {
            ClientWireFormat.ANTHROPIC_MESSAGES -> requestJson
            ClientWireFormat.OPENAI_CHAT -> openAiChatAsAnthropic(requestJson)
            ClientWireFormat.OPENAI_RESPONSES -> {
                val chat = WireTranslators.openAiResponsesToOpenAiChat(requestJson, target)
                openAiChatAsAnthropic(chat)
            }
            ClientWireFormat.GEMINI_NATIVE -> geminiAsAnthropic(requestJson)
        }

        return when (format) {
            ProviderApiFormat.ANTHROPIC_MESSAGES -> {
                val url = "$baseUrl/messages"
                val payload = buildJsonObject {
                    sourceAsAnthropic.forEach { (k, v) ->
                        if (k == "model") put("model", target.modelId)
                        else if (k == "stream") put("stream", stream)
                        else put(k, v)
                    }
                    if ("model" !in sourceAsAnthropic) put("model", target.modelId)
                    if ("max_tokens" !in sourceAsAnthropic) put("max_tokens", 8192)
                    put("stream", stream)
                }
                Request.Builder()
                    .url(url)
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("content-type", "application/json")
                    .post(payload.toString().toRequestBody(mediaJson))
                    .build()
            }

            ProviderApiFormat.GEMINI_NATIVE, ProviderApiFormat.VERTEX_AI -> {
                val gemPayload = WireTranslators.anthropicToGemini(sourceAsAnthropic, target)
                val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
                val url = if (format == ProviderApiFormat.VERTEX_AI) {
                    val project = cfg.providerExtraSettings["vertex_project_id"]?.trim().orEmpty()
                    val loc = cfg.providerExtraSettings["vertex_location"]?.trim()?.ifBlank { "global" } ?: "global"
                    if (project.isBlank()) return null
                    "$baseUrl/v1/projects/$project/locations/$loc/publishers/google/models/${target.modelId}:$action"
                } else {
                    "$baseUrl/models/${target.modelId}:$action"
                }
                val builder = Request.Builder()
                    .url(url)
                    .header("content-type", "application/json")
                    .post(gemPayload.toString().toRequestBody(mediaJson))
                if (format == ProviderApiFormat.VERTEX_AI) {
                    builder.header("Authorization", "Bearer $apiKey")
                } else {
                    builder.header("x-goog-api-key", apiKey)
                }
                builder.build()
            }

            ProviderApiFormat.CLOUDFLARE_WORKERS_AI -> {
                val accountId = cfg.providerExtraSettings["cloudflare_account_id"]?.trim().orEmpty()
                if (accountId.isBlank()) return null
                val chatPayload = if (clientFormat == ClientWireFormat.OPENAI_CHAT) {
                    buildJsonObject {
                        requestJson.forEach { (k, v) -> if (k != "model" && k != "stream") put(k, v) }
                        put("model", target.modelId)
                        put("stream", stream)
                    }
                } else {
                    WireTranslators.anthropicToOpenAiChat(sourceAsAnthropic, target).let { base ->
                        buildJsonObject {
                            base.forEach { (k, v) -> put(k, v) }
                            put("stream", stream)
                        }
                    }
                }
                val url = "$baseUrl/accounts/$accountId/ai/v1/chat/completions"
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $apiKey")
                    .header("content-type", "application/json")
                    .post(chatPayload.toString().toRequestBody(mediaJson))
                    .build()
            }

            ProviderApiFormat.OPENAI_CHAT -> {
                val chatPayload = when (clientFormat) {
                    ClientWireFormat.OPENAI_CHAT -> buildJsonObject {
                        requestJson.forEach { (k, v) -> if (k != "model" && k != "stream") put(k, v) }
                        put("model", target.modelId)
                        put("stream", stream)
                    }
                    ClientWireFormat.OPENAI_RESPONSES -> WireTranslators.openAiResponsesToOpenAiChat(requestJson, target).let { base ->
                        buildJsonObject {
                            base.forEach { (k, v) -> put(k, v) }
                            put("stream", stream)
                        }
                    }
                    else -> WireTranslators.anthropicToOpenAiChat(sourceAsAnthropic, target).let { base ->
                        buildJsonObject {
                            base.forEach { (k, v) -> put(k, v) }
                            put("stream", stream)
                        }
                    }
                }
                Request.Builder()
                    .url("$baseUrl/chat/completions")
                    .header("Authorization", "Bearer $apiKey")
                    .header("content-type", "application/json")
                    .post(chatPayload.toString().toRequestBody(mediaJson))
                    .build()
            }

            ProviderApiFormat.OPENAI_CODEX -> {
                val codexPayload = WireTranslators.anthropicToCodexResponses(sourceAsAnthropic, target)
                val reqBuilder = Request.Builder()
                    .url("$baseUrl/responses")
                    .header("Authorization", "Bearer $apiKey")
                    .header("originator", "codex_cli_rs")
                    .header("Accept", "text/event-stream")
                    .header("content-type", "application/json")
                    .post(codexPayload.toString().toRequestBody(mediaJson))
                if (cfg.openaiAccountId.isNotBlank()) {
                    reqBuilder.header("ChatGPT-Account-ID", cfg.openaiAccountId)
                }
                reqBuilder.build()
            }
        }
    }

    private fun convertNonStreamingResponse(
        clientFormat: ClientWireFormat,
        upstreamFormat: ProviderApiFormat,
        rawBody: String,
        requestedModel: String,
    ): JsonObject {
        if (upstreamFormat == ProviderApiFormat.OPENAI_CODEX) {
            val asAnth = WireTranslators.codexSseToAnthropicResponse(rawBody, requestedModel)
            return when (clientFormat) {
                ClientWireFormat.ANTHROPIC_MESSAGES -> asAnth
                ClientWireFormat.OPENAI_CHAT ->
                    WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnth, requestedModel)
                ClientWireFormat.OPENAI_RESPONSES -> {
                    val chat = WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnth, requestedModel)
                    WireTranslators.openAiChatToResponses(chat, requestedModel)
                }
                ClientWireFormat.GEMINI_NATIVE -> WireTranslators.anthropicResponseToGemini(asAnth)
            }
        }
        val parsed = WireTranslators.parseObject(rawBody)
        val asAnthropic = when (upstreamFormat) {
            ProviderApiFormat.ANTHROPIC_MESSAGES -> parsed
            ProviderApiFormat.GEMINI_NATIVE, ProviderApiFormat.VERTEX_AI ->
                WireTranslators.geminiToAnthropicResponse(parsed, requestedModel)
            else -> WireTranslators.openAiChatToAnthropicResponse(parsed, requestedModel)
        }
        return when (clientFormat) {
            ClientWireFormat.ANTHROPIC_MESSAGES -> asAnthropic
            ClientWireFormat.OPENAI_CHAT ->
                WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnthropic, requestedModel)
            ClientWireFormat.OPENAI_RESPONSES -> {
                val chat = WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnthropic, requestedModel)
                WireTranslators.openAiChatToResponses(chat, requestedModel)
            }
            ClientWireFormat.GEMINI_NATIVE -> WireTranslators.anthropicResponseToGemini(asAnthropic)
        }
    }

    private suspend fun streamRelay(
        response: Response,
        clientFormat: ClientWireFormat,
        upstreamFormat: ProviderApiFormat,
        requestedModel: String,
        emitLine: suspend (String) -> Unit,
    ) {
        response.use { resp ->
            val source = resp.body?.source() ?: return
            // Passthrough when wire format matches natively
            if ((clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES && upstreamFormat == ProviderApiFormat.ANTHROPIC_MESSAGES) ||
                (clientFormat == ClientWireFormat.OPENAI_CHAT && upstreamFormat == ProviderApiFormat.OPENAI_CHAT) ||
                (clientFormat == ClientWireFormat.GEMINI_NATIVE && upstreamFormat == ProviderApiFormat.GEMINI_NATIVE)
            ) {
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    emitLine(line + "\n")
                }
                return
            }

            if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
                (upstreamFormat == ProviderApiFormat.OPENAI_CHAT || upstreamFormat == ProviderApiFormat.CLOUDFLARE_WORKERS_AI)
            ) {
                relayOpenAiSseAsAnthropic(source, requestedModel, emitLine)
                return
            }

            if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
                (upstreamFormat == ProviderApiFormat.GEMINI_NATIVE || upstreamFormat == ProviderApiFormat.VERTEX_AI)
            ) {
                relayGeminiSseAsAnthropic(source, requestedModel, emitLine)
                return
            }

            if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
                upstreamFormat == ProviderApiFormat.OPENAI_CODEX
            ) {
                relayCodexSseAsAnthropic(source, requestedModel, emitLine)
                return
            }

            // Fallback: aggregate stream chunks into complete object and emit wire SSE
            val fullText = StringBuilder()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]" || data.isBlank()) continue
                runCatching {
                    val obj = WireTranslators.parseObject(data)
                    val deltaText = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("delta")?.jsonObject?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull
                        ?: obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull
                    if (!deltaText.isNullOrEmpty()) fullText.append(deltaText)
                }
            }
            when (clientFormat) {
                ClientWireFormat.OPENAI_CHAT -> {
                    val chunk = buildJsonObject {
                        put("id", "chatcmpl_${UUID.randomUUID().toString().take(12)}")
                        put("object", "chat.completion.chunk")
                        put("created", System.currentTimeMillis() / 1000L)
                        put("model", requestedModel)
                        put("choices", kotlinx.serialization.json.buildJsonArray {
                            add(buildJsonObject {
                                put("index", 0)
                                put("delta", buildJsonObject {
                                    put("role", "assistant")
                                    put("content", fullText.toString())
                                })
                                put("finish_reason", "stop")
                            })
                        })
                    }
                    emitLine("data: $chunk\n\n")
                    emitLine("data: [DONE]\n\n")
                }
                ClientWireFormat.OPENAI_RESPONSES -> {
                    val respObj = buildJsonObject {
                        put("id", "resp_${UUID.randomUUID().toString().take(12)}")
                        put("status", "completed")
                        put("output_text", fullText.toString())
                    }
                    emitLine("event: response.output_text.delta\ndata: ${buildJsonObject { put("delta", fullText.toString()) }}\n\n")
                    emitLine("event: response.completed\ndata: ${buildJsonObject { put("response", respObj) }}\n\n")
                }
                else -> {
                    val anth = buildJsonObject {
                        put("id", "msg_${UUID.randomUUID().toString().take(12)}")
                        put("model", requestedModel)
                        put("stop_reason", "end_turn")
                        put("content", kotlinx.serialization.json.buildJsonArray {
                            add(buildJsonObject { put("type", "text"); put("text", fullText.toString()) })
                        })
                    }
                    emitLine(WireTranslators.emitAnthropicSseFromComplete(anth))
                }
            }
        }
    }

    private suspend fun relayOpenAiSseAsAnthropic(
        source: okio.BufferedSource,
        requestedModel: String,
        emitLine: suspend (String) -> Unit,
    ) {
        val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
        emitLine("event: message_start\ndata: ${
            buildJsonObject {
                put("type", "message_start")
                put("message", buildJsonObject {
                    put("id", msgId)
                    put("type", "message")
                    put("role", "assistant")
                    put("model", requestedModel)
                    put("content", JsonArray(emptyList()))
                    put("usage", buildJsonObject { put("input_tokens", 0); put("output_tokens", 0) })
                })
            }
        }\n\n")

        var blockIdx = -1
        var currentKind: String? = null
        val toolIndexMap = mutableMapOf<Int, Int>()
        var stopReason = "end_turn"
        var outTokens = 0

        suspend fun closeCurrentBlock() {
            if (blockIdx >= 0 && currentKind != null) {
                emitLine("event: content_block_stop\ndata: ${
                    buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
                }\n\n")
                currentKind = null
            }
        }

        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") break
            if (payload.isEmpty()) continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            (chunk["usage"] as? JsonObject)?.get("completion_tokens")?.jsonPrimitiveOrNull()?.intOrNull?.let {
                outTokens = it
            }
            val choice = chunk["choices"]?.jsonArray?.firstOrNull() as? JsonObject ?: continue
            val finish = choice["finish_reason"]?.jsonPrimitiveOrNull()?.contentOrNull
            if (finish == "tool_calls") stopReason = "tool_use"
            else if (finish == "length") stopReason = "max_tokens"

            val delta = choice["delta"] as? JsonObject ?: continue
            val think = delta["reasoning_content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: delta["reasoning"]?.jsonPrimitiveOrNull()?.contentOrNull
            if (!think.isNullOrEmpty()) {
                if (currentKind != "thinking") {
                    closeCurrentBlock()
                    blockIdx++
                    currentKind = "thinking"
                    emitLine("event: content_block_start\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_start")
                            put("index", blockIdx)
                            put("content_block", buildJsonObject { put("type", "thinking"); put("thinking", "") })
                        }
                    }\n\n")
                }
                emitLine("event: content_block_delta\ndata: ${
                    buildJsonObject {
                        put("type", "content_block_delta")
                        put("index", blockIdx)
                        put("delta", buildJsonObject { put("type", "thinking_delta"); put("thinking", think) })
                    }
                }\n\n")
            }

            val text = delta["content"]?.jsonPrimitiveOrNull()?.contentOrNull
            if (!text.isNullOrEmpty()) {
                if (currentKind != "text") {
                    closeCurrentBlock()
                    blockIdx++
                    currentKind = "text"
                    emitLine("event: content_block_start\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_start")
                            put("index", blockIdx)
                            put("content_block", buildJsonObject { put("type", "text"); put("text", "") })
                        }
                    }\n\n")
                }
                emitLine("event: content_block_delta\ndata: ${
                    buildJsonObject {
                        put("type", "content_block_delta")
                        put("index", blockIdx)
                        put("delta", buildJsonObject { put("type", "text_delta"); put("text", text) })
                    }
                }\n\n")
            }

            val toolCalls = delta["tool_calls"] as? JsonArray
            toolCalls?.forEach { tcEl ->
                val tc = tcEl as? JsonObject ?: return@forEach
                val tcIdx = tc["index"]?.jsonPrimitiveOrNull()?.intOrNull ?: 0
                val mappedBlock = toolIndexMap[tcIdx]
                if (mappedBlock == null) {
                    closeCurrentBlock()
                    blockIdx++
                    currentKind = "tool_use"
                    toolIndexMap[tcIdx] = blockIdx
                    val fn = tc["function"] as? JsonObject
                    val id = tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_${UUID.randomUUID().toString().take(8)}"
                    val name = fn?.get("name")?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                    emitLine("event: content_block_start\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_start")
                            put("index", blockIdx)
                            put("content_block", buildJsonObject {
                                put("type", "tool_use")
                                put("id", id)
                                put("name", name)
                                put("input", buildJsonObject {})
                            })
                        }
                    }\n\n")
                }
                val argsChunk = (tc["function"] as? JsonObject)?.get("arguments")?.jsonPrimitiveOrNull()?.contentOrNull
                if (!argsChunk.isNullOrEmpty()) {
                    emitLine("event: content_block_delta\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_delta")
                            put("index", toolIndexMap[tcIdx] ?: blockIdx)
                            put("delta", buildJsonObject { put("type", "input_json_delta"); put("partial_json", argsChunk) })
                        }
                    }\n\n")
                }
            }
        }

        if (blockIdx < 0) {
            blockIdx = 0
            currentKind = "text"
            emitLine("event: content_block_start\ndata: ${
                buildJsonObject {
                    put("type", "content_block_start")
                    put("index", 0)
                    put("content_block", buildJsonObject { put("type", "text"); put("text", "") })
                }
            }\n\n")
        }
        closeCurrentBlock()
        emitLine("event: message_delta\ndata: ${
            buildJsonObject {
                put("type", "message_delta")
                put("delta", buildJsonObject { put("stop_reason", stopReason) })
                put("usage", buildJsonObject { put("output_tokens", outTokens) })
            }
        }\n\n")
        emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
    }

    private suspend fun relayGeminiSseAsAnthropic(
        source: okio.BufferedSource,
        requestedModel: String,
        emitLine: suspend (String) -> Unit,
    ) {
        val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
        emitLine("event: message_start\ndata: ${
            buildJsonObject {
                put("type", "message_start")
                put("message", buildJsonObject {
                    put("id", msgId)
                    put("type", "message")
                    put("role", "assistant")
                    put("model", requestedModel)
                    put("content", JsonArray(emptyList()))
                })
            }
        }\n\n")

        var blockIdx = -1
        var activeKind: String? = null
        var stopReason = "end_turn"
        var outTokens = 0

        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            (chunk["usageMetadata"] as? JsonObject)?.get("candidatesTokenCount")?.jsonPrimitiveOrNull()?.intOrNull?.let {
                outTokens = it
            }
            val cand = chunk["candidates"]?.jsonArray?.firstOrNull() as? JsonObject ?: continue
            val parts = (cand["content"] as? JsonObject)?.get("parts") as? JsonArray ?: continue
            for (pEl in parts) {
                val p = pEl as? JsonObject ?: continue
                val isThought = p["thought"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
                val text = p["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                if (!text.isNullOrEmpty()) {
                    val targetKind = if (isThought) "thinking" else "text"
                    if (activeKind != targetKind) {
                        if (blockIdx >= 0) {
                            emitLine("event: content_block_stop\ndata: ${buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }}\n\n")
                        }
                        blockIdx++
                        activeKind = targetKind
                        emitLine("event: content_block_start\ndata: ${
                            buildJsonObject {
                                put("type", "content_block_start")
                                put("index", blockIdx)
                                put("content_block", buildJsonObject {
                                    put("type", targetKind)
                                    put(targetKind, "")
                                })
                            }
                        }\n\n")
                    }
                    emitLine("event: content_block_delta\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_delta")
                            put("index", blockIdx)
                            put("delta", buildJsonObject {
                                put("type", if (isThought) "thinking_delta" else "text_delta")
                                put(targetKind, text)
                            })
                        }
                    }\n\n")
                }
                val fn = p["functionCall"] as? JsonObject
                if (fn != null) {
                    stopReason = "tool_use"
                    if (blockIdx >= 0) {
                        emitLine("event: content_block_stop\ndata: ${buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }}\n\n")
                    }
                    blockIdx++
                    activeKind = null
                    val toolId = "toolu_${UUID.randomUUID().toString().take(8)}"
                    WireTranslators.recordGeminiThoughtSignature(
                        toolId,
                        p["thoughtSignature"]?.jsonPrimitiveOrNull()?.contentOrNull,
                    )
                    emitLine("event: content_block_start\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_start")
                            put("index", blockIdx)
                            put("content_block", buildJsonObject {
                                put("type", "tool_use")
                                put("id", toolId)
                                put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                                put("input", buildJsonObject {})
                            })
                        }
                    }\n\n")
                    emitLine("event: content_block_delta\ndata: ${
                        buildJsonObject {
                            put("type", "content_block_delta")
                            put("index", blockIdx)
                            put("delta", buildJsonObject {
                                put("type", "input_json_delta")
                                put("partial_json", fn["args"]?.toString() ?: "{}")
                            })
                        }
                    }\n\n")
                    emitLine("event: content_block_stop\ndata: ${buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }}\n\n")
                }
            }
        }
        if (activeKind != null && blockIdx >= 0) {
            emitLine("event: content_block_stop\ndata: ${buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }}\n\n")
        }
        emitLine("event: message_delta\ndata: ${
            buildJsonObject {
                put("type", "message_delta")
                put("delta", buildJsonObject { put("stop_reason", stopReason) })
                put("usage", buildJsonObject { put("output_tokens", outTokens) })
            }
        }\n\n")
        emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
    }

    private suspend fun relayCodexSseAsAnthropic(
        source: okio.BufferedSource,
        requestedModel: String,
        emitLine: suspend (String) -> Unit,
    ) {
        val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
        emitLine("event: message_start\ndata: ${
            buildJsonObject {
                put("type", "message_start")
                put("message", buildJsonObject {
                    put("id", msgId)
                    put("type", "message")
                    put("role", "assistant")
                    put("model", requestedModel)
                    put("content", JsonArray(emptyList()))
                    put("usage", buildJsonObject { put("input_tokens", 0); put("output_tokens", 0) })
                })
            }
        }\n\n")

        var blockIdx = -1
        var activeKind: String? = null
        var streamedAnyText = false
        var streamedAnyTool = false
        var stopReason = "end_turn"
        var outTokens = 0
        val codexToolBlocks = mutableMapOf<String, Int>()
        val codexToolArgsSeen = mutableMapOf<String, Boolean>()

        suspend fun closeBlock() {
            if (activeKind != null && blockIdx >= 0) {
                emitLine("event: content_block_stop\ndata: ${
                    buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
                }\n\n")
                activeKind = null
            }
        }

        suspend fun ensureBlock(kind: String) {
            if (activeKind != kind) {
                closeBlock()
                blockIdx++
                activeKind = kind
                emitLine("event: content_block_start\ndata: ${
                    buildJsonObject {
                        put("type", "content_block_start")
                        put("index", blockIdx)
                        put("content_block", buildJsonObject {
                            put("type", kind)
                            put(kind, "")
                        })
                    }
                }\n\n")
            }
        }

        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            when (chunk["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "response.reasoning_summary_text.delta" -> {
                    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    if (delta.isNotEmpty()) {
                        ensureBlock("thinking")
                        emitLine("event: content_block_delta\ndata: ${
                            buildJsonObject {
                                put("type", "content_block_delta")
                                put("index", blockIdx)
                                put("delta", buildJsonObject {
                                    put("type", "thinking_delta")
                                    put("thinking", delta)
                                })
                            }
                        }\n\n")
                    }
                }
                "response.output_text.delta" -> {
                    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    if (delta.isNotEmpty()) {
                        streamedAnyText = true
                        ensureBlock("text")
                        emitLine("event: content_block_delta\ndata: ${
                            buildJsonObject {
                                put("type", "content_block_delta")
                                put("index", blockIdx)
                                put("delta", buildJsonObject {
                                    put("type", "text_delta")
                                    put("text", delta)
                                })
                            }
                        }\n\n")
                    }
                }
                "response.output_item.added" -> {
                    val item = chunk["item"] as? JsonObject
                    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                        closeBlock()
                        blockIdx++
                        activeKind = "tool_use"
                        streamedAnyTool = true
                        stopReason = "tool_use"
                        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "item_$blockIdx"
                        val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_${UUID.randomUUID().toString().take(8)}"
                        val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                        codexToolBlocks[itemId] = blockIdx
                        codexToolArgsSeen[itemId] = false
                        emitLine("event: content_block_start\ndata: ${
                            buildJsonObject {
                                put("type", "content_block_start")
                                put("index", blockIdx)
                                put("content_block", buildJsonObject {
                                    put("type", "tool_use")
                                    put("id", callId)
                                    put("name", name)
                                    put("input", buildJsonObject {})
                                })
                            }
                        }\n\n")
                        val initialArgs = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                        if (initialArgs.isNotEmpty()) {
                            codexToolArgsSeen[itemId] = true
                            emitLine("event: content_block_delta\ndata: ${
                                buildJsonObject {
                                    put("type", "content_block_delta")
                                    put("index", blockIdx)
                                    put("delta", buildJsonObject {
                                        put("type", "input_json_delta")
                                        put("partial_json", initialArgs)
                                    })
                                }
                            }\n\n")
                        }
                    }
                }
                "response.function_call_arguments.delta" -> {
                    val itemId = chunk["item_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    val targetIdx = codexToolBlocks[itemId]
                    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    if (targetIdx != null && delta.isNotEmpty()) {
                        codexToolArgsSeen[itemId] = true
                        emitLine("event: content_block_delta\ndata: ${
                            buildJsonObject {
                                put("type", "content_block_delta")
                                put("index", targetIdx)
                                put("delta", buildJsonObject {
                                    put("type", "input_json_delta")
                                    put("partial_json", delta)
                                })
                            }
                        }\n\n")
                    }
                }
                "response.output_item.done" -> {
                    val item = chunk["item"] as? JsonObject
                    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                        val targetIdx = codexToolBlocks[itemId]
                        if (targetIdx != null && codexToolArgsSeen[itemId] != true) {
                            val finalArgs = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            if (finalArgs.isNotEmpty()) {
                                codexToolArgsSeen[itemId] = true
                                emitLine("event: content_block_delta\ndata: ${
                                    buildJsonObject {
                                        put("type", "content_block_delta")
                                        put("index", targetIdx)
                                        put("delta", buildJsonObject {
                                            put("type", "input_json_delta")
                                            put("partial_json", finalArgs)
                                        })
                                    }
                                }\n\n")
                            }
                        }
                        if (activeKind == "tool_use" && blockIdx == targetIdx) {
                            closeBlock()
                        }
                    }
                }
                "response.completed" -> {
                    val resp = chunk["response"] as? JsonObject
                    (resp?.get("usage") as? JsonObject)?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull?.let {
                        outTokens = it
                    }
                    if (!streamedAnyText) {
                        val fallbackText = resp?.get("output_text")?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                        if (fallbackText.isNotEmpty()) {
                            streamedAnyText = true
                            ensureBlock("text")
                            emitLine("event: content_block_delta\ndata: ${
                                buildJsonObject {
                                    put("type", "content_block_delta")
                                    put("index", blockIdx)
                                    put("delta", buildJsonObject {
                                        put("type", "text_delta")
                                        put("text", fallbackText)
                                    })
                                }
                            }\n\n")
                        }
                    }
                    if (!streamedAnyTool) {
                        (resp?.get("output") as? JsonArray)?.forEach { outEl ->
                            val item = outEl as? JsonObject ?: return@forEach
                            if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                                closeBlock()
                                blockIdx++
                                activeKind = "tool_use"
                                streamedAnyTool = true
                                stopReason = "tool_use"
                                val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "toolu_${UUID.randomUUID().toString().take(8)}"
                                val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                                val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
                                emitLine("event: content_block_start\ndata: ${
                                    buildJsonObject {
                                        put("type", "content_block_start")
                                        put("index", blockIdx)
                                        put("content_block", buildJsonObject {
                                            put("type", "tool_use")
                                            put("id", callId)
                                            put("name", name)
                                            put("input", buildJsonObject {})
                                        })
                                    }
                                }\n\n")
                                emitLine("event: content_block_delta\ndata: ${
                                    buildJsonObject {
                                        put("type", "content_block_delta")
                                        put("index", blockIdx)
                                        put("delta", buildJsonObject {
                                            put("type", "input_json_delta")
                                            put("partial_json", args)
                                        })
                                    }
                                }\n\n")
                                closeBlock()
                            }
                        }
                    }
                }
            }
        }

        if (blockIdx < 0) {
            ensureBlock("text")
        }
        closeBlock()
        emitLine("event: message_delta\ndata: ${
            buildJsonObject {
                put("type", "message_delta")
                put("delta", buildJsonObject { put("stop_reason", stopReason) })
                put("usage", buildJsonObject { put("output_tokens", outTokens) })
            }
        }\n\n")
        emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
    }

    suspend fun testProvider(providerId: String): ProviderCheckResult = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        val desc = ProviderCatalog.byId(providerId)
        val keys = cfg.apiKeysFor(providerId)
        val baseUrl = cfg.baseUrlFor(providerId).trimEnd('/')
        if (desc != null && desc.staticCredential == null && !desc.isLocal && keys.isEmpty()) {
            return@withContext ProviderCheckResult(providerId, false, "Nenhuma chave de API configurada.")
        }
        if (baseUrl.isBlank()) {
            return@withContext ProviderCheckResult(providerId, false, "URL base está vazia.")
        }

        val modelsResult = fetchModels(providerId)
        if (modelsResult.isSuccess) {
            val models = modelsResult.getOrDefault(emptyList())
            if (models.isNotEmpty()) {
                configStore.update { cur ->
                    cur.copy(discoveredModels = cur.discoveredModels + (providerId to models))
                }
            }
            return@withContext ProviderCheckResult(
                providerId = providerId,
                ok = true,
                message = "Conectado (${models.size} modelos encontrados).",
                models = models,
            )
        }
        val err = modelsResult.exceptionOrNull()?.message ?: "Falha na conexão"
        ProviderCheckResult(providerId, false, err)
    }

    suspend fun refreshAllConfiguredModels(): Map<String, List<String>> = withContext(Dispatchers.IO) {
        val cfg = configStore.current()
        val updated = linkedMapOf<String, List<String>>()
        val candidateIds = ProviderCatalog.ALL.filter { it.isConfigured(cfg) }.map { it.providerId } +
            cfg.customProviders.map { it.providerId }
        for (pid in candidateIds.distinct()) {
            fetchModels(pid).onSuccess { models ->
                if (models.isNotEmpty()) updated[pid] = models
            }
        }
        if (updated.isNotEmpty()) {
            configStore.update { cur ->
                cur.copy(discoveredModels = cur.discoveredModels + updated)
            }
        }
        updated
    }

    suspend fun fetchModels(providerId: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cfg = configStore.current()
            val desc = ProviderCatalog.byId(providerId)
            val baseUrl = cfg.baseUrlFor(providerId).trimEnd('/')
            if (baseUrl.isBlank()) error("Base URL is empty")
            val apiKey = desc?.staticCredential ?: cfg.apiKeysFor(providerId).firstOrNull().orEmpty()
            if (apiKey.isBlank() && desc?.isLocal != true) error("Missing API key")

            if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
                onBeforeOpenAiCodexAttempt?.invoke()
            }
            val latestCfg = if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) configStore.current() else cfg
            val activeApiKey = if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
                latestCfg.openaiAccessToken.ifBlank { apiKey }
            } else {
                apiKey
            }

            val client = buildClient(latestCfg, providerId)
            val reqBuilder = Request.Builder()
            when {
                desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX -> {
                    reqBuilder.url("$baseUrl/models?client_version=1.0.0")
                        .header("Authorization", "Bearer $activeApiKey")
                        .header("originator", "codex_cli_rs")
                    if (latestCfg.openaiAccountId.isNotBlank()) {
                        reqBuilder.header("ChatGPT-Account-ID", latestCfg.openaiAccountId)
                    }
                }
                desc?.apiFormat == ProviderApiFormat.GEMINI_NATIVE -> {
                    reqBuilder.url("$baseUrl/models?pageSize=200")
                        .header("x-goog-api-key", activeApiKey)
                }
                desc?.apiFormat == ProviderApiFormat.ANTHROPIC_MESSAGES -> {
                    reqBuilder.url("$baseUrl/models")
                        .header("x-api-key", activeApiKey)
                        .header("anthropic-version", "2023-06-01")
                }
                providerId == "ollama" -> {
                    reqBuilder.url("${baseUrl.removeSuffix("/v1")}/api/tags")
                }
                else -> {
                    val modelsUrl = if (baseUrl.endsWith("/models")) baseUrl else "$baseUrl/models"
                    reqBuilder.url(modelsUrl)
                    if (activeApiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $activeApiKey")
                }
            }

            client.newCall(reqBuilder.get().build()).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${bodyStr.take(200).ifBlank { resp.message }}")
                }
                val root = WireTranslators.parseObject(bodyStr)
                val rawList: List<String> = when {
                    root["data"] is JsonArray -> root["data"]!!.jsonArray.mapNotNull { el ->
                        (el as? JsonObject)?.get("id")?.jsonPrimitiveOrNull()?.contentOrNull
                    }
                    root["models"] is JsonArray -> root["models"]!!.jsonArray.mapNotNull { el ->
                        val obj = el as? JsonObject ?: return@mapNotNull null
                        if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
                            val vis = obj["visibility"]?.jsonPrimitiveOrNull()?.contentOrNull
                            if (vis != null && vis != "list") return@mapNotNull null
                            return@mapNotNull obj["slug"]?.jsonPrimitiveOrNull()?.contentOrNull
                                ?: obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                        }
                        val methods = (obj["supportedGenerationMethods"] as? JsonArray)
                            ?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }
                        if (methods != null && "generateContent" !in methods) return@mapNotNull null
                        obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.removePrefix("models/")
                            ?: obj["model"]?.jsonPrimitiveOrNull()?.contentOrNull
                            ?: obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                    }
                    else -> emptyList()
                }
                val filtered = if (providerId == "nvidia_nim") {
                    rawList.filterNot { it in ProviderCatalog.nvidiaNimExclusions }
                } else {
                    rawList
                }
                filtered.distinct().sorted()
            }
        }
    }

    private fun openAiChatAsAnthropic(req: JsonObject): JsonObject {
        val sys = mutableListOf<String>()
        val msgs = mutableListOf<JsonObject>()
        req["messages"]?.jsonArray?.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            val role = obj["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
            if (role == "system" || role == "developer") {
                obj["content"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { sys += it }
            } else {
                msgs += obj
            }
        }
        return buildJsonObject {
            put("model", req["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "")
            if (sys.isNotEmpty()) put("system", sys.joinToString("\n"))
            put("messages", JsonArray(msgs))
            req["max_tokens"]?.let { put("max_tokens", it) }
            req["temperature"]?.let { put("temperature", it) }
            req["top_p"]?.let { put("top_p", it) }
        }
    }

    private fun geminiAsAnthropic(req: JsonObject): JsonObject {
        val msgs = mutableListOf<JsonObject>()
        (req["contents"] as? JsonArray)?.forEach { el ->
            val c = el as? JsonObject ?: return@forEach
            val role = if (c["role"]?.jsonPrimitiveOrNull()?.contentOrNull == "model") "assistant" else "user"
            val text = (c["parts"] as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull }
                ?.joinToString("")
                .orEmpty()
            msgs += buildJsonObject {
                put("role", role)
                put("content", text)
            }
        }
        return buildJsonObject {
            put("messages", JsonArray(msgs))
            (req["systemInstruction"] as? JsonObject)?.get("parts")?.let { parts ->
                val txt = (parts as? JsonArray)
                    ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull }
                    ?.joinToString("\n")
                if (!txt.isNullOrBlank()) put("system", txt)
            }
        }
    }
}
