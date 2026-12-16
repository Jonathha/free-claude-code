package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.options
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun Route.installFccProxyStatusRoutes(
    bindHost: String,
    bindPort: Int,
    configStore: SecureConfigStore,
    providerClient: ProviderHttpClient,
    access: FccProxyAccess,
) {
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
        call.respondFccProxyJson(HttpStatusCode.OK, body)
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
        call.respondFccProxyJson(HttpStatusCode.OK, body)
    }

    get("/v1/models") {
        if (!access.verifyProxyAuth(call)) return@get
        call.respondFccProxyJson(HttpStatusCode.OK, buildFccOpenAiModelsList(configStore))
    }

    get("/muse-code/models") {
        if (!access.verifyProxyAuth(call)) return@get
        call.respondFccProxyJson(HttpStatusCode.OK, buildFccOpenAiModelsList(configStore))
    }
}
