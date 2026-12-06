package com.example.fcc

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.fcc.agent.AgentCapabilitiesSnapshot
import com.example.fcc.agent.AgentOrchestrator
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.AgentSystemPromptBuilder
import com.example.fcc.agent.AgentTerminalBridge
import com.example.fcc.agent.LocalToolExecutor
import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.AdminApiController
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProviderHttpClient
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.secrets.CredentialOperationGate
import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretMeta
import com.example.fcc.secrets.SecretRedactor
import com.example.fcc.secrets.SecretStore
import com.example.fcc.secrets.StoredSecret
import com.example.fcc.secrets.toMeta
import com.example.fcc.shizuku.ShizukuManager
import io.ktor.http.ContentType
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class AgentSystemTest {

    private class InMemorySecretStore : SecretStore {
        private val entries = linkedMapOf<String, StoredSecret>()
        override fun get(name: String): StoredSecret? = entries[name]
        override fun metas(): List<SecretMeta> = entries.values.map(StoredSecret::toMeta).sortedBy { it.name }
        override fun putAll(entries: List<StoredSecret>) {
            entries.forEach { this.entries[it.name] = it }
        }
        override fun remove(name: String): Boolean = this.entries.remove(name) != null
        override fun secretValues(): List<Pair<String, String>> =
            entries.values.filter { it.secret && it.value.isNotEmpty() }.map { it.name to it.value }
    }

    private fun createHarness(): Triple<AssetExtractor, AgentTerminalBridge, LocalToolExecutor> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logBuffer = ProxyLogBuffer()
        val store = SecureConfigStore(context)
        val assets = AssetExtractor(context).apply { ensureExtracted() }
        val providerClient = ProviderHttpClient(store, logBuffer)
        lateinit var proxyRef: FccProxyServer
        val admin = AdminApiController(store, assets, providerClient, logBuffer) { false }
        proxyRef = FccProxyServer(store, providerClient, admin, logBuffer)
        val shizuku = ShizukuManager(context, logBuffer)
        val bridge = AgentTerminalBridge(context, store, assets, proxyRef, shizuku, logBuffer)
        val secretStore = InMemorySecretStore()
        val executor = LocalToolExecutor(
            assetExtractor = assets,
            terminalBridge = bridge,
            secretBroker = SecretBroker(secretStore),
            secretInjector = SecretInjector(secretStore),
            secretRedactor = SecretRedactor(secretStore),
            credentialGate = CredentialOperationGate(),
        )
        return Triple(assets, bridge, executor)
    }

    @Test
    fun systemPromptAdaptsToShizukuAndTeachesCodeAndPreviewFormatting() {
        val noShizukuSnap = AgentCapabilitiesSnapshot(
            workspacePath = "/data/user/0/app/files/workspace",
            filesDirPath = "/data/user/0/app/files",
            currentWorkingDir = "/data/user/0/app/files/workspace",
            shizukuStatusLabel = "Aguardando permissão",
            shizukuReady = false,
            shizukuUid = null,
            availableBinaries = listOf("sh", "ls", "cat", "grep"),
            deviceModel = "Test Device",
            androidSdkInt = 35,
            supportedAbis = listOf("arm64-v8a"),
            freeSpaceMb = 2048,
            proxyRunning = true,
            proxyPort = 8082,
            activeModelRef = "openai/gpt-5.4",
        )
        val promptNoShizuku = AgentSystemPromptBuilder.build(noShizukuSnap)
        assertTrue(promptNoShizuku.contains("NÃO está autorizado/ativo"))
        assertTrue(promptNoShizuku.contains("```kotlin:MainActivity.kt"))
        assertTrue(promptNoShizuku.contains("publish_preview"))

        val withShizuku = noShizukuSnap.copy(shizukuReady = true, shizukuStatusLabel = "Ativo (uid 2000)", shizukuUid = 2000)
        val promptWithShizuku = AgentSystemPromptBuilder.build(withShizuku)
        assertTrue(promptWithShizuku.contains("O Shizuku está ATIVO"))
        assertTrue(promptWithShizuku.contains("NÃO é acesso root"))
    }

    @Test
    fun localToolExecutorEnforcesBoundariesAndRunsWorkspaceTools() = runBlocking {
        val (assets, _, executor) = createHarness()

        val writeRes = executor.execute(
            "write_file",
            buildJsonObject {
                put("path", "notas/teste_agente.txt")
                put("content", "linha 1\nlinha 2\nsegredo_local_ok")
            },
        )
        assertTrue(writeRes.ok)

        val readRes = executor.execute(
            "read_file",
            buildJsonObject { put("path", "notas/teste_agente.txt") },
        )
        assertTrue(readRes.ok)
        assertTrue(readRes.output.contains("segredo_local_ok"))

        val searchRes = executor.execute(
            "search_files",
            buildJsonObject { put("query", "segredo_local_ok") },
        )
        assertTrue(searchRes.ok)
        assertTrue(searchRes.output.contains("teste_agente.txt"))

        val outsideWorkspaceFile = java.io.File(assets.workspaceDir.parentFile, "fora_do_workspace.txt")
        val outsideWrite = executor.execute(
            "write_file",
            buildJsonObject {
                put("path", outsideWorkspaceFile.absolutePath)
                put("content", "ok_fora")
            },
        )
        assertTrue(outsideWrite.ok)
        assertTrue(outsideWorkspaceFile.readText() == "ok_fora")

        val shizukuWithoutGrant = executor.execute(
            "run_terminal_command",
            buildJsonObject {
                put("command", "id")
                put("use_shizuku", true)
            },
        )
        assertFalse(shizukuWithoutGrant.ok)

        val previewRes = executor.execute(
            "publish_preview",
            buildJsonObject {
                put("title", "Site Aleatório")
                put("html", "<html><body><h1>Olá</h1></body></html>")
                put("filename", "site_teste.html")
            },
        )
        assertTrue(previewRes.ok)
        assertNotNull(previewRes.previewArtifact)
        assertTrue(File(previewRes.previewArtifact!!.filePath).exists())
    }

    @Test
    fun orchestratorExecutesMultiStepToolLoopAndProducesSingleCohesiveResponse() = runBlocking {
        val (assets, bridge, executor) = createHarness()
        val mockPort = ServerSocket(0).use { it.localPort }
        val callCounter = AtomicInteger(0)
        val receivedBodies = mutableListOf<String>()

        val mockServer = embeddedServer(CIO, host = "127.0.0.1", port = mockPort) {
            routing {
                post("/v1/messages") {
                    val body = call.receiveText()
                    receivedBodies += body
                    val step = callCounter.incrementAndGet()
                    call.respondTextWriter(contentType = ContentType.Text.EventStream) {
                        if (step == 1) {
                            write("event: message_start\ndata: {\"type\":\"message_start\",\"message\":{\"id\":\"m1\",\"type\":\"message\",\"role\":\"assistant\",\"content\":[]}}\n\n")
                            write("event: content_block_start\ndata: {\"type\":\"content_block_start\",\"index\":0,\"content_block\":{\"type\":\"text\",\"text\":\"\"}}\n\n")
                            write("event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"[[FCC_ACTIVITY: Preparando a operação]]\\nVou salvar o arquivo solicitado.\"}}\n\n")
                            write("event: content_block_stop\ndata: {\"type\":\"content_block_stop\",\"index\":0}\n\n")
                            write("event: content_block_start\ndata: {\"type\":\"content_block_start\",\"index\":1,\"content_block\":{\"type\":\"tool_use\",\"id\":\"toolu_write_1\",\"name\":\"write_file\",\"input\":{}}}\n\n")
                            write("event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"index\":1,\"delta\":{\"type\":\"input_json_delta\",\"partial_json\":\"{\\\"path\\\":\\\"multi_step.txt\\\",\\\"content\\\":\\\"ok_multi_step\\\"}\"}}\n\n")
                            write("event: content_block_stop\ndata: {\"type\":\"content_block_stop\",\"index\":1}\n\n")
                            write("event: message_delta\ndata: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"tool_use\"}}\n\n")
                            write("event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n")
                        } else {
                            write("event: message_start\ndata: {\"type\":\"message_start\",\"message\":{\"id\":\"m2\",\"type\":\"message\",\"role\":\"assistant\",\"content\":[]}}\n\n")
                            write("event: content_block_start\ndata: {\"type\":\"content_block_start\",\"index\":0,\"content_block\":{\"type\":\"text\",\"text\":\"\"}}\n\n")
                            write("event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"Arquivo salvo e verificado!\"}}\n\n")
                            write("event: content_block_stop\ndata: {\"type\":\"content_block_stop\",\"index\":0}\n\n")
                            write("event: message_delta\ndata: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\"}}\n\n")
                            write("event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n")
                        }
                        flush()
                    }
                }
            }
        }.start(wait = false)

        try {
            val orchestrator = AgentOrchestrator(
                terminalBridge = bridge,
                toolExecutor = executor,
                logBuffer = ProxyLogBuffer(),
                configProvider = { FccConfig(model = "openai/gpt-5.4", port = mockPort) },
                endpointUrlProvider = { "http://127.0.0.1:$mockPort/v1/messages" },
                httpClient = OkHttpClient(),
            )

            val initialMessages = listOf(
                buildJsonObject {
                    put("role", "user")
                    put("content", "Crie multi_step.txt com ok_multi_step")
                }
            )
            val snapshots = mutableListOf<AgentPhase>()
            var activitySeenWhileRunning = false
            val finalSnap = orchestrator.runTurn(initialMessages) { snap ->
                snapshots += snap.phase
                if (snap.steps.any { it.toolName == "progress_note" && it.status == AgentStepStatus.RUNNING }) {
                    activitySeenWhileRunning = true
                }
            }

            assertTrue(finalSnap.isFinished)
            assertFalse(finalSnap.isError)
            assertEquals(AgentPhase.COMPLETED, finalSnap.phase)
            assertEquals(2, callCounter.get())
            assertTrue(finalSnap.text.contains("Vou salvar o arquivo solicitado."))
            assertTrue(finalSnap.text.contains("Arquivo salvo e verificado!"))
            assertEquals(2, finalSnap.steps.size)
            assertEquals("progress_note", finalSnap.steps.first().toolName)
            assertEquals("Preparando a operação", finalSnap.steps.first().title)
            assertTrue(activitySeenWhileRunning)
            assertTrue(finalSnap.steps.all { it.status == AgentStepStatus.DONE })
            assertFalse(finalSnap.text.contains("FCC_ACTIVITY"))
            assertFalse(receivedBodies[1].contains("Preparando a operação"))
            assertTrue(File(assets.workspaceDir, "multi_step.txt").readText() == "ok_multi_step")
            assertTrue(receivedBodies[1].contains("toolu_write_1"))
            assertTrue(receivedBodies[1].contains("tool_result"))
        } finally {
            mockServer.stop(200, 500)
        }
    }
}
