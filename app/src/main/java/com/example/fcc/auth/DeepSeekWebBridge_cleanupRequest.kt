package com.example.fcc.auth


internal fun DeepSeekWebBridge.cleanupRequest(reqId: String) {
        activeStreams.remove(reqId)?.close()
        if (requestMutex.isLocked) {
            runCatching { requestMutex.unlock() }
        }
    }
