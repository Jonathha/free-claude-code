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
        // The app-wide cleartext policy exists for OpenCode's user-selected LAN hosts. FCC provider
        // traffic outside loopback stays on HTTPS.
        .addInterceptor { chain ->
            val url = chain.request().url
            if (!url.isHttps && !isLoopbackHost(url.host)) {
                throw java.io.IOException("HTTPS is required for non-loopback provider endpoints")
            }
            chain.proceed(chain.request())
        }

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

private fun isLoopbackHost(host: String): Boolean {
    val clean = host.lowercase().removeSuffix(".").removePrefix("[").removeSuffix("]")
    if (clean == "localhost" || clean.endsWith(".localhost")) return true
    // 10.0.2.2 is the Android emulator's alias for the host's own loopback.
    if (clean == "10.0.2.2" || clean == "::1" || clean == "0:0:0:0:0:0:0:1") return true
    val parts = clean.split('.')
    return parts.size == 4 &&
        parts[0] == "127" &&
        parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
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
