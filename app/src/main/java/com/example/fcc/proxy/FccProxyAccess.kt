package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.header
import io.ktor.server.routing.RoutingCall
import java.security.MessageDigest

internal class FccProxyAccess(
    private val configStore: SecureConfigStore,
    private val adminController: AdminApiController,
    private val logBuffer: ProxyLogBuffer,
) {
    suspend fun verifyProxyAuth(call: RoutingCall): Boolean {
        val cfg = configStore.current()
        if (AdminAccess.localExecutionStarted && !AdminAccess.protectedProxy(cfg)) {
            call.respondFccProxyError(HttpStatusCode.Forbidden, "Protected proxy authentication required")
            return false
        }
        if (!cfg.proxyAuthEnabled) return true
        val expected = cfg.proxyAuthToken

        val authHeader = call.request.header(HttpHeaders.Authorization)
            ?.removePrefix("Bearer ")
            ?.removePrefix("bearer ")
            ?.trim()
        val xApiKey = call.request.header("x-api-key")?.trim()
        val xGoogKey = call.request.header("x-goog-api-key")?.trim()
        val queryKey = call.request.queryParameters["key"]?.trim()

        val candidate = authHeader ?: xApiKey ?: xGoogKey ?: queryKey
        if (expected.isNotBlank() && candidate != null && constantTimeEquals(candidate, expected)) {
            return true
        }
        call.respondFccProxyError(HttpStatusCode.Unauthorized, "Unauthorized: invalid or missing proxy auth token")
        return false
    }

    suspend fun requireAdmin(call: RoutingCall): Boolean {
        if (!requireLoopback(call)) return false
        if (!com.example.BuildConfig.FCC_EMBEDDED_OC) return true
        val port = call.request.local.localPort
        if (call.request.header(HttpHeaders.Host) == "127.0.0.1:$port" &&
            AdminAccess.accepts(port, call.request.header("X-FCC-Admin"))) return true
        call.respondFccProxyError(HttpStatusCode.Unauthorized, "Abra o painel pelo aplicativo FCC.")
        return false
    }

    suspend fun requireLoopback(call: RoutingCall): Boolean {
        val remote = call.request.local.remoteHost
        if (adminController.isLoopbackAddress(remote)) return true
        logBuffer.warn("Security", "Rejected non-loopback admin request from $remote")
        call.respondFccProxyError(HttpStatusCode.Forbidden, "Admin UI is restricted to localhost")
        return false
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }
}
