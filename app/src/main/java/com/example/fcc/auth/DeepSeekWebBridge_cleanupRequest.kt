package com.example.fcc.auth


internal fun DeepSeekWebBridge.cleanupRequest(reqId: String) {
        val channel = activeStreams.remove(reqId) ?: return
        channel.close()
        if (requestMutex.isLocked) {
            runCatching { requestMutex.unlock() }
        }
    }
