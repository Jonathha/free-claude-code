package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun createFccProxyHttpServer(
    bindHost: String,
    bindPort: Int,
    configStore: SecureConfigStore,
    providerClient: ProviderHttpClient,
    adminController: AdminApiController,
    logBuffer: ProxyLogBuffer,
    onStopRequested: () -> Unit,
): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> {
    val access = FccProxyAccess(configStore, adminController, logBuffer)
    val inference = FccProxyInference(configStore, providerClient, logBuffer)
    return embeddedServer(CIO, port = bindPort, host = bindHost) {
        routing {
            installFccProxyStatusRoutes(bindHost, bindPort, configStore, providerClient, access)
            installFccProxyInferenceRoutes(access, inference)

            post("/stop") {
                if (!access.requireLoopback(call)) return@post
                if (!access.verifyProxyAuth(call)) return@post
                call.respondFccProxyJson(HttpStatusCode.OK, buildJsonObject { put("status", "stopping") })
                onStopRequested()
            }

            installFccProxyAdminPages(adminController, access)
            installFccProxyAdminApiRoutes(adminController, access)
        }
    }
}

internal suspend fun RoutingCall.respondFccProxyJson(status: HttpStatusCode, obj: JsonObject) {
    respondText(obj.toString(), ContentType.Application.Json, status)
}

internal suspend fun RoutingCall.respondFccProxyError(status: HttpStatusCode, message: String) {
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
