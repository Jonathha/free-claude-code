package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock

internal suspend fun ProviderHttpClient.acquireRateSlot(cfg: FccConfig, providerId: String) {
    val limit = cfg.providerRateLimit.coerceAtLeast(0)
    val windowMs = cfg.providerRateWindow.coerceAtLeast(1) * 1000L
    if (limit <= 0) return
    while (true) {
        var sleepMs = 0L
        rateMutex.withLock {
            val now = System.currentTimeMillis()
            val queue = windowTimestamps.getOrPut(providerId) { ArrayDeque() }
            while (queue.isNotEmpty() && now - queue.first() >= windowMs) {
                queue.removeFirst()
            }
            if (queue.size < limit) {
                queue.addLast(now)
            } else {
                sleepMs = (windowMs - (now - queue.first())).coerceAtLeast(50L)
            }
        }
        if (sleepMs == 0L) return
        delay(sleepMs)
    }
}
