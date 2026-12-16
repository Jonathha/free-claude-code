package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ResolvedRoute
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.atomic.AtomicLong

class ProviderHttpClient(
    internal val configStore: SecureConfigStore,
    internal val logBuffer: ProxyLogBuffer,
) {
    internal val rateMutex = Mutex()
    internal val windowTimestamps = mutableMapOf<String, ArrayDeque<Long>>()
    internal val concurrencyLock = Any()

    @Volatile
    internal var cachedConcurrencyLimit: Int = -1

    @Volatile
    internal var semaphore: Semaphore = Semaphore(2)

    val totalRequests = AtomicLong(0L)
    val failedRequests = AtomicLong(0L)

    @Volatile
    var lastError: String? = null
        internal set

    @Volatile
    var onBeforeOpenAiCodexAttempt: (suspend () -> Unit)? = null

    @Volatile
    internal var onDeepSeekWebDispatch: (suspend (
        clientFormat: ClientWireFormat,
        sourceAsAnthropic: JsonObject,
        target: com.example.fcc.model.ModelTarget,
        requestedModel: String,
        stream: Boolean,
    ) -> AttemptResult)? = null

    suspend fun dispatch(
        clientFormat: ClientWireFormat,
        requestJson: JsonObject,
        route: ResolvedRoute,
        stream: Boolean,
    ): ProxyDispatchResult = dispatchImpl(clientFormat, requestJson, route, stream)

    suspend fun testProvider(providerId: String): ProviderCheckResult =
        testProviderImpl(providerId)

    suspend fun refreshAllConfiguredModels(): Map<String, List<String>> =
        refreshAllConfiguredModelsImpl()

    suspend fun fetchModels(providerId: String): Result<List<String>> =
        fetchModelsImpl(providerId)
}
