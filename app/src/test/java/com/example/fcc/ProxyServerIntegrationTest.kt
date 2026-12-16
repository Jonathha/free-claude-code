package com.example.fcc

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.AdminApiController
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
class ProxyServerIntegrationTest {

    private lateinit var context: Context
    private lateinit var store: SecureConfigStore
    private lateinit var server: FccProxyServer
    private var port: Int = 18082
    private val http = OkHttpClient()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        port = ServerSocket(0).use { it.localPort }
        val logBuffer = ProxyLogBuffer()
        store = SecureConfigStore(context)
        store.replace(FccConfig(port = port, proxyAuthEnabled = true, proxyAuthToken = "test_secret_token"))
        val assets = AssetExtractor(context).apply { ensureExtracted() }
        val providerClient = ProviderHttpClient(store, logBuffer)
        lateinit var proxyRef: FccProxyServer
        val admin = AdminApiController(store, assets, providerClient, logBuffer) {
            proxyRef.isRunning()
        }
        proxyRef = FccProxyServer(store, providerClient, admin, logBuffer)
        server = proxyRef
        assertTrue(server.start(port))
    }

    @After
    fun teardown() {
        server.stop()
    }

    @Test
    fun localSetupPersistsOneTokenAndRunningProxyReadsIt() {
        val initial = store.current()
        val results = List(4) { java.util.concurrent.CompletableFuture.supplyAsync { store.ensureLocalProxyAuth() } }
        val ready = results.first().join()
        assertTrue(results.all { it.join() == ready })
        assertEquals(initial.copy(proxyAuthToken = ready.proxyAuthToken), ready)
        assertEquals(ready, SecureConfigStore(context).current())
        val models = Request.Builder().url("http://127.0.0.1:$port/v1/models").build()
        http.newCall(models).execute().use { assertEquals(401, it.code) }
        val auth = models.newBuilder().header("x-api-key", ready.proxyAuthToken).build()
        http.newCall(auth).execute().use { assertEquals(200, it.code) }
    }

    @Test
    fun healthAndLoopbackAuthEnforcementWork() {
        val healthReq = Request.Builder().url("http://127.0.0.1:$port/health").get().build()
        http.newCall(healthReq).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = WireTranslators.parseObject(resp.body!!.string())
            assertEquals("ok", body["status"]?.jsonPrimitiveOrNull()?.contentOrNull)
            assertEquals(true, body["auth_enabled"]?.jsonPrimitiveOrNull()?.booleanOrNull)
        }

        // Unauthenticated /v1/models must be rejected when proxyAuthEnabled = true
        val unauthModels = Request.Builder().url("http://127.0.0.1:$port/v1/models").get().build()
        http.newCall(unauthModels).execute().use { resp ->
            assertEquals(401, resp.code)
        }

        // Authenticated /v1/models returns model list
        val authModels = Request.Builder()
            .url("http://127.0.0.1:$port/v1/models")
            .header("Authorization", "Bearer test_secret_token")
            .get()
            .build()
        http.newCall(authModels).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = WireTranslators.parseObject(resp.body!!.string())
            assertTrue(body["data"]!!.jsonArray.isNotEmpty())
        }

        // count_tokens works with x-api-key header
        val countReq = Request.Builder()
            .url("http://127.0.0.1:$port/v1/messages/count_tokens")
            .header("x-api-key", "test_secret_token")
            .post("""{"messages":[{"role":"user","content":"hello android proxy"}]}""".toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(countReq).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        // Admin UI HTML + status endpoint on loopback
        val adminStatus = Request.Builder().url("http://127.0.0.1:$port/admin/api/status").get().build()
        http.newCall(adminStatus).execute().use { resp ->
            assertEquals(if (com.example.BuildConfig.FCC_EMBEDDED_OC) 401 else 200, resp.code)
        }
        if (com.example.BuildConfig.FCC_EMBEDDED_OC) {
            val access = com.example.fcc.proxy.AdminAccess
            val code = access.issue(port)
            val authorized = adminStatus.newBuilder().header("X-FCC-Admin", code).build()
            http.newCall(authorized).execute().use { assertEquals(200, it.code) }
            access.revoke()
            http.newCall(authorized).execute().use { assertEquals(401, it.code) }
        }
    }
}
