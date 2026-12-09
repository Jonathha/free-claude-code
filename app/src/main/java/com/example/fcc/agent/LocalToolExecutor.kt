package com.example.fcc.agent

import com.example.fcc.config.AssetExtractor
import com.example.fcc.memory.ProjectMemoryStore
import com.example.fcc.secrets.CredentialOperationGate
import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretRedactor
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit

class LocalToolExecutor internal constructor(
    internal val assetExtractor: AssetExtractor,
    internal val terminalBridge: AgentTerminalBridge,
    internal val secretBroker: SecretBroker,
    internal val secretInjector: SecretInjector,
    internal val secretRedactor: SecretRedactor,
    internal val credentialGate: CredentialOperationGate,
    internal val projectMemory: ProjectMemoryStore? = null,
) {
    internal val fileReadVersions = FileReadVersions()
    internal val http get() = SharedToolHttp.publicClient
    internal val secretHttp get() = SharedToolHttp.secretClient

    fun describePendingStep(toolName: String, args: JsonObject): Triple<String, String, AgentStepIconKind> =
        describePendingStepImpl(toolName, args)

    suspend fun execute(toolName: String, args: JsonObject): ToolExecutionResult =
        executeTool(toolName, args)



}

private object SharedToolHttp {
    val publicClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    val secretClient: OkHttpClient by lazy {
        publicClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}

/** Cancellation stays attached until the response body has been consumed and closed. */
internal suspend fun <T> Call.executeForTool(read: (Response) -> T): T =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                if (!continuation.isActive) {
                    runCatching { response.close() }
                    return
                }
                val result = runCatching { response.use { read(it) } }
                continuation.resumeWith(result)
            }
        })
    }
