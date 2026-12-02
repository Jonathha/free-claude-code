package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import kotlinx.coroutines.sync.Semaphore
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit

internal fun buildClient(cfg: FccConfig, providerId: String? = null): OkHttpClient {
    val builder = OkHttpClient.Builder()
        .connectTimeout((cfg.httpConnectTimeoutSec * 1000).toLong().coerceAtLeast(1000L), TimeUnit.MILLISECONDS)
        .readTimeout((cfg.httpReadTimeoutSec * 1000).toLong().coerceAtLeast(5000L), TimeUnit.MILLISECONDS)
        .writeTimeout((cfg.httpWriteTimeoutSec * 1000).toLong().coerceAtLeast(5000L), TimeUnit.MILLISECONDS)

    val proxyUrl = providerId?.let { cfg.providerProxies[it] }?.trim().orEmpty()
    if (proxyUrl.isNotEmpty()) {
        runCatching {
            val uri = URI(proxyUrl)
            if (!uri.host.isNullOrBlank() && uri.port > 0) {
                val pType = if (uri.scheme?.startsWith("socks") == true) Proxy.Type.SOCKS else Proxy.Type.HTTP
                builder.proxy(Proxy(pType, InetSocketAddress(uri.host, uri.port)))
            }
        }
    }
    return builder.build()
}

internal fun ProviderHttpClient.semaphoreFor(cfg: FccConfig): Semaphore {
    val target = cfg.providerMaxConcurrency.coerceIn(1, 32)
    synchronized(concurrencyLock) {
        if (cachedConcurrencyLimit != target) {
            cachedConcurrencyLimit = target
            semaphore = Semaphore(target)
        }
        return semaphore
    }
}
