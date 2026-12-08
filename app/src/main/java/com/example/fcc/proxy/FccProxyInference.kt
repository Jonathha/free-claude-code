package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.RoutingCall
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

internal const val AGENT_ROUTE_HEADER = "X-FCC-Agent-Route"
internal const val AGENT_CONTEXT_ROUTE_HEADER = "X-FCC-Agent-Context-Route"

internal class FccProxyInference(
    private val configStore: SecureConfigStore,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
) {
    suspend fun handleGeminiEndpoint(call: RoutingCall) {
        val resource = call.parameters.getAll("resource")?.joinToString("/").orEmpty()
        val colonIdx = resource.lastIndexOf(':')
        val modelName = if (colonIdx > 0) resource.substring(0, colonIdx) else resource
        val action = if (colonIdx > 0) resource.substring(colonIdx + 1) else "generateContent"
        val isStream = action.startsWith("streamGenerateContent")
        handleInference(call, ClientWireFormat.GEMINI_NATIVE, modelOverride = modelName, forceStream = isStream)
    }

    suspend fun handleInference(
        call: RoutingCall,
        format: ClientWireFormat,
        modelOverride: String?,
        forceStream: Boolean?,
    ) {
        val raw = call.receiveText()
        val reqJson = runCatching { WireTranslators.parseObject(raw) }.getOrNull()
        if (reqJson == null) {
            call.respondFccProxyError(HttpStatusCode.BadRequest, "Invalid JSON request body")
            return
        }
        val requestedModel = modelOverride ?: reqJson["model"]?.jsonPrimitiveOrNull()?.contentOrNull
        val stream = forceStream ?: (reqJson["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull == true)
        val cfg = configStore.current()
        val route = cfg.resolveRoute(requestedModel)
        logBuffer.info("Proxy", "${format.name} -> ${route.primary.fullRef} (stream=$stream, effort=${route.primary.reasoning.wireValue})")

        fun includeTarget(ref: String?, header: String = AGENT_ROUTE_HEADER) {
            if (ref != null && call.request.headers[AGENT_ROUTE_HEADER] == "1") {
                call.response.header(header, java.net.URLEncoder.encode(ref, "UTF-8"))
            }
        }
        when (val result = providerClient.dispatch(format, reqJson, route, stream)) {
            is ProxyDispatchResult.JsonSuccess -> {
                call.respondFccProxyJson(HttpStatusCode.fromValue(result.statusCode), result.body)
            }
            is ProxyDispatchResult.SseSuccess -> {
                includeTarget("${result.providerId}/${result.modelId}")
                call.respondTextWriter(contentType = ContentType.Text.EventStream, status = HttpStatusCode.OK) {
                    result.writeSse { chunk ->
                        write(chunk)
                        flush()
                    }
                }
            }
            is ProxyDispatchResult.Failure -> {
                includeTarget(result.targetRef)
                includeTarget(result.contextLimitTargetRef, AGENT_CONTEXT_ROUTE_HEADER)
                call.respondFccProxyError(HttpStatusCode.fromValue(result.statusCode), result.message)
            }
        }
    }
}
