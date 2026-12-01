package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.header
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.options
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.security.MessageDigest

sealed interface ProxyServerState {
    data object Stopped : ProxyServerState
    data class Starting(val host: String, val port: Int) : ProxyServerState
    data class Running(val host: String, val port: Int, val startedAtMs: Long) : ProxyServerState
    data class Error(val message: String) : ProxyServerState
}

class FccProxyServer(
    private val configStore: SecureConfigStore,
    val providerClient: ProviderHttpClient,
    val adminController: AdminApiController,
    private val logBuffer: ProxyLogBuffer,
    private val onStopRequested: () -> Unit = {},
) {
    private val _state = MutableStateFlow<ProxyServerState>(ProxyServerState.Stopped)
    val state: StateFlow<ProxyServerState> = _state.asStateFlow()

    private val lock = Any()
    private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    fun isRunning(): Boolean = _state.value is ProxyServerState.Running

    fun start(overridePort: Int? = null): Boolean {
        synchronized(lock) {
            if (engine != null && _state.value is ProxyServerState.Running) return true
            val cfg = configStore.current()
            val bindHost = "127.0.0.1"
            val bindPort = (overridePort ?: cfg.port).coerceIn(1024, 65535)
            _state.value = ProxyServerState.Starting(bindHost, bindPort)
            return try {
                val server = createServer(bindHost, bindPort)
                server.start(wait = false)
                engine = server
                _state.value = ProxyServerState.Running(bindHost, bindPort, System.currentTimeMillis())
                logBuffer.info("Server", "FCC Proxy started on http://$bindHost:$bindPort (auth=${cfg.proxyAuthEnabled})")
                true
            } catch (e: Throwable) {
                engine = null
                val msg = e.message ?: e.javaClass.simpleName
                _state.value = ProxyServerState.Error(msg)
                logBuffer.error("Server", "Failed to start proxy on $bindHost:$bindPort: $msg")
                false
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            val srv = engine
            engine = null
            runCatching { srv?.stop(300, 1000) }
            if (_state.value != ProxyServerState.Stopped) {
                _state.value = ProxyServerState.Stopped
                logBuffer.info("Server", "FCC Proxy stopped")
            }
        }
    }

    fun restart(): Boolean {
        stop()
        return start()
    }

    private fun createServer(
        bindHost: String,
        bindPort: Int,
    ): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> {
        return embeddedServer(CIO, port = bindPort, host = bindHost) {
            routing {
                options("/{...}") {
                    call.response.header(HttpHeaders.AccessControlAllowOrigin, "http://127.0.0.1:$bindPort")
                    call.response.header(HttpHeaders.AccessControlAllowMethods, "GET, POST, OPTIONS, DELETE")
                    call.response.header(HttpHeaders.AccessControlAllowHeaders, "Authorization, Content-Type, x-api-key, x-goog-api-key, anthropic-version")
                    call.respondText("", status = HttpStatusCode.NoContent)
                }

                head("/") { call.respondText("", status = HttpStatusCode.OK) }
                head("/health") { call.respondText("", status = HttpStatusCode.OK) }
                head("/v1/models") { call.respondText("", status = HttpStatusCode.OK) }

                get("/") {
                    val cfg = configStore.current()
                    val body = buildJsonObject {
                        put("service", "Free Claude Code (Android)")
                        put("status", "ok")
                        put("host", bindHost)
                        put("port", bindPort)
                        put("model", cfg.model)
                        put("auth_enabled", cfg.proxyAuthEnabled)
                    }
                    call.respondJson(HttpStatusCode.OK, body)
                }

                get("/health") {
                    val cfg = configStore.current()
                    val body = buildJsonObject {
                        put("status", "ok")
                        put("service", "fcc-android-proxy")
                        put("port", bindPort)
                        put("model", cfg.model)
                        put("auth_enabled", cfg.proxyAuthEnabled)
                        put("total_requests", providerClient.totalRequests.get())
                    }
                    call.respondJson(HttpStatusCode.OK, body)
                }

                get("/v1/models") {
                    if (!verifyProxyAuth(call)) return@get
                    call.respondJson(HttpStatusCode.OK, buildOpenAiModelsList())
                }

                get("/muse-code/models") {
                    if (!verifyProxyAuth(call)) return@get
                    call.respondJson(HttpStatusCode.OK, buildOpenAiModelsList())
                }

                post("/v1/messages") {
                    if (!verifyProxyAuth(call)) return@post
                    handleInference(call, ClientWireFormat.ANTHROPIC_MESSAGES, modelOverride = null, forceStream = null)
                }

                post("/v1/messages/count_tokens") {
                    if (!verifyProxyAuth(call)) return@post
                    val raw = call.receiveText()
                    val req = runCatching { WireTranslators.parseObject(raw) }.getOrNull()
                    if (req == null) {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid JSON body")
                        return@post
                    }
                    val count = WireTranslators.countAnthropicTokens(req)
                    call.respondJson(HttpStatusCode.OK, buildJsonObject { put("input_tokens", count) })
                }

                post("/v1/chat/completions") {
                    if (!verifyProxyAuth(call)) return@post
                    handleInference(call, ClientWireFormat.OPENAI_CHAT, modelOverride = null, forceStream = null)
                }

                post("/v1/responses") {
                    if (!verifyProxyAuth(call)) return@post
                    handleInference(call, ClientWireFormat.OPENAI_RESPONSES, modelOverride = null, forceStream = null)
                }

                post("/v1/models/{resource...}") {
                    if (!verifyProxyAuth(call)) return@post
                    handleGeminiEndpoint(call)
                }

                post("/v1beta/models/{resource...}") {
                    if (!verifyProxyAuth(call)) return@post
                    handleGeminiEndpoint(call)
                }

                post("/stop") {
                    if (!requireLoopback(call)) return@post
                    if (!verifyProxyAuth(call)) return@post
                    call.respondJson(HttpStatusCode.OK, buildJsonObject { put("status", "stopping") })
                    onStopRequested()
                }

                // Loopback-only Admin UI & APIs
                get("/admin") { serveAdminPage(call) }
                get("/admin/model_config") { serveAdminPage(call) }
                get("/admin/messaging") { serveAdminPage(call) }
                get("/admin/integrations") { serveAdminPage(call) }

                get("/admin/assets/{version}/{file...}") {
                    if (!requireLoopback(call)) return@get
                    val filename = call.parameters.getAll("file")?.joinToString("/").orEmpty()
                    val asset = adminController.readAsset(filename)
                    if (asset == null) {
                        call.respondError(HttpStatusCode.NotFound, "Admin asset not found")
                    } else {
                        call.respondBytes(asset.first, ContentType.parse(asset.second))
                    }
                }

                get("/admin/api/status") {
                    if (!requireLoopback(call)) return@get
                    call.respondJson(HttpStatusCode.OK, adminController.getStatusJson())
                }

                get("/admin/api/config") {
                    if (!requireLoopback(call)) return@get
                    call.respondJson(HttpStatusCode.OK, adminController.getConfigJson())
                }

                post("/admin/api/config/apply") {
                    if (!requireLoopback(call)) return@post
                    val body = runCatching { WireTranslators.parseObject(call.receiveText()) }.getOrNull()
                    if (body == null) {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid JSON")
                        return@post
                    }
                    call.respondJson(HttpStatusCode.OK, adminController.applyConfigJson(body))
                }

                get("/admin/api/models") {
                    if (!requireLoopback(call)) return@get
                    call.respondJson(HttpStatusCode.OK, adminController.getModelsJson())
                }

                post("/admin/api/models/refresh") {
                    if (!requireLoopback(call)) return@post
                    call.respondJson(HttpStatusCode.OK, adminController.refreshModelsJson())
                }

                post("/admin/api/providers/{providerId}/test") {
                    if (!requireLoopback(call)) return@post
                    val pid = call.parameters["providerId"].orEmpty()
                    call.respondJson(HttpStatusCode.OK, adminController.testProviderJson(pid))
                }

                get("/admin/api/providers/{providerId}/local-status") {
                    if (!requireLoopback(call)) return@get
                    val pid = call.parameters["providerId"].orEmpty()
                    call.respondJson(HttpStatusCode.OK, adminController.testProviderJson(pid))
                }
            }
        }
    }

    private suspend fun serveAdminPage(call: RoutingCall) {
        if (!requireLoopback(call)) return
        val html = adminController.renderAdminHtml()
        if (html == null) {
            call.respondError(HttpStatusCode.NotFound, "Admin UI assets missing")
        } else {
            call.respondText(html, ContentType.Text.Html, HttpStatusCode.OK)
        }
    }

    private suspend fun handleGeminiEndpoint(call: RoutingCall) {
        val resource = call.parameters.getAll("resource")?.joinToString("/").orEmpty()
        val colonIdx = resource.lastIndexOf(':')
        val modelName = if (colonIdx > 0) resource.substring(0, colonIdx) else resource
        val action = if (colonIdx > 0) resource.substring(colonIdx + 1) else "generateContent"
        val isStream = action.startsWith("streamGenerateContent")
        handleInference(call, ClientWireFormat.GEMINI_NATIVE, modelOverride = modelName, forceStream = isStream)
    }

    private suspend fun handleInference(
        call: RoutingCall,
        format: ClientWireFormat,
        modelOverride: String?,
        forceStream: Boolean?,
    ) {
        val raw = call.receiveText()
        val reqJson = runCatching { WireTranslators.parseObject(raw) }.getOrNull()
        if (reqJson == null) {
            call.respondError(HttpStatusCode.BadRequest, "Invalid JSON request body")
            return
        }
        val requestedModel = modelOverride ?: reqJson["model"]?.jsonPrimitiveOrNull()?.contentOrNull
        val stream = forceStream ?: (reqJson["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull == true)
        val cfg = configStore.current()
        val route = cfg.resolveRoute(requestedModel)
        logBuffer.info("Proxy", "${format.name} -> ${route.primary.fullRef} (stream=$stream, effort=${route.primary.reasoning.wireValue})")

        when (val result = providerClient.dispatch(format, reqJson, route, stream)) {
            is ProxyDispatchResult.JsonSuccess -> {
                call.respondJson(HttpStatusCode.fromValue(result.statusCode), result.body)
            }
            is ProxyDispatchResult.SseSuccess -> {
                call.respondTextWriter(contentType = ContentType.Text.EventStream, status = HttpStatusCode.OK) {
                    result.writeSse { chunk ->
                        write(chunk)
                        flush()
                    }
                }
            }
            is ProxyDispatchResult.Failure -> {
                call.respondError(HttpStatusCode.fromValue(result.statusCode), result.message)
            }
        }
    }

    private suspend fun verifyProxyAuth(call: RoutingCall): Boolean {
        val cfg = configStore.current()
        if (!cfg.proxyAuthEnabled) return true
        val expected = cfg.proxyAuthToken
        if (expected.isBlank()) return true

        val authHeader = call.request.header(HttpHeaders.Authorization)
            ?.removePrefix("Bearer ")
            ?.removePrefix("bearer ")
            ?.trim()
        val xApiKey = call.request.header("x-api-key")?.trim()
        val xGoogKey = call.request.header("x-goog-api-key")?.trim()
        val queryKey = call.request.queryParameters["key"]?.trim()

        val candidate = authHeader ?: xApiKey ?: xGoogKey ?: queryKey
        if (candidate != null && constantTimeEquals(candidate, expected)) {
            return true
        }
        call.respondError(HttpStatusCode.Unauthorized, "Unauthorized: invalid or missing proxy auth token")
        return false
    }

    private suspend fun requireLoopback(call: RoutingCall): Boolean {
        val remote = call.request.local.remoteHost
        if (adminController.isLoopbackAddress(remote)) return true
        logBuffer.warn("Security", "Rejected non-loopback admin request from $remote")
        call.respondError(HttpStatusCode.Forbidden, "Admin UI is restricted to localhost")
        return false
    }

    private fun buildOpenAiModelsList(): JsonObject {
        val cfg = configStore.current()
        val now = System.currentTimeMillis() / 1000L
        val ids = linkedSetOf(
            "claude-sonnet-4-6",
            "claude-opus-4-6",
            "claude-haiku-4-5",
            cfg.model,
        )
        ids.addAll(cfg.allModelRefs())
        return buildJsonObject {
            put("object", "list")
            put("data", buildJsonArray {
                ids.forEach { id ->
                    val owner = id.substringBefore('/', "fcc")
                    add(buildJsonObject {
                        put("id", id)
                        put("object", "model")
                        put("created", now)
                        put("owned_by", if (ProviderCatalog.byId(owner) != null) owner else "fcc")
                    })
                }
            })
        }
    }

    private suspend fun RoutingCall.respondJson(status: HttpStatusCode, obj: JsonObject) {
        respondText(obj.toString(), ContentType.Application.Json, status)
    }

    private suspend fun RoutingCall.respondError(status: HttpStatusCode, message: String) {
        val obj = buildJsonObject {
            put("type", "error")
            put("error", buildJsonObject {
                put("type", "proxy_error")
                put("message", message)
            })
            put("detail", message)
        }
        respondText(obj.toString(), ContentType.Application.Json, status)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }
}
