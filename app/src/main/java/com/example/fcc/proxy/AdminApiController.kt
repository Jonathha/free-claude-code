package com.example.fcc.proxy

import com.example.BuildConfig
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import kotlinx.serialization.json.JsonObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

class AdminApiController(
    private val configStore: SecureConfigStore,
    private val assetExtractor: AssetExtractor,
    private val providerClient: ProviderHttpClient,
    private val logBuffer: ProxyLogBuffer,
    private val isServerRunning: () -> Boolean,
) {
    private val instanceId: String = UUID.randomUUID().toString()
    private val catalogRevision = AtomicLong(1L)

    fun assetVersion(): String = BuildConfig.VERSION_NAME

    fun isLoopbackAddress(host: String?): Boolean {
        val h = host?.trim()?.lowercase().orEmpty()
        return h == "127.0.0.1" || h == "localhost" || h == "::1" || h == "0:0:0:0:0:0:0:1"
    }

    fun renderAdminHtml(): String? {
        val raw = assetExtractor.readAssetText("admin_static/index.html") ?: return null
        val html = raw.replace("__FCC_VERSION__", assetVersion())
        return if (BuildConfig.FCC_EMBEDDED_OC)
            html.replace("<head>", "<head><meta name=\"fcc-admin-auth\" content=\"required\">")
        else html
    }

    fun readAsset(filename: String): Pair<ByteArray, String>? {
        val bytes = assetExtractor.readAdminStaticBytes(filename) ?: return null
        val contentType = when {
            filename.endsWith(".js") -> "text/javascript; charset=utf-8"
            filename.endsWith(".css") -> "text/css; charset=utf-8"
            filename.endsWith(".svg") -> "image/svg+xml"
            filename.endsWith(".png") -> "image/png"
            else -> "application/octet-stream"
        }
        return bytes to contentType
    }

    fun getStatusJson(): JsonObject =
        buildAdminStatusJson(configStore, isServerRunning, instanceId, catalogRevision::get)

    fun getModelsJson(): JsonObject = buildAdminModelsJson(configStore)

    suspend fun refreshModelsJson(): JsonObject =
        refreshAdminModelsJson(providerClient, ::getModelsJson) { catalogRevision.incrementAndGet() }

    suspend fun testProviderJson(providerId: String): JsonObject =
        testAdminProviderJson(providerClient, providerId) { catalogRevision.incrementAndGet() }

    fun getConfigJson(): JsonObject =
        buildAdminConfigJson(configStore, assetExtractor, catalogRevision::get)

    fun applyConfigJson(payload: JsonObject): JsonObject =
        applyAdminConfigJson(configStore, logBuffer, payload) { catalogRevision.incrementAndGet() }
}
