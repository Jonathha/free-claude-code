package com.example.fcc.auth


internal fun DeepSeekWebBridge.cleanupRequest(reqId: String) {
        val channel = synchronized(activeStreams) {
            submittedRequests.remove(reqId)
            activeStreams.remove(reqId)
        } ?: return
        channel.close()
        if (pendingTurn?.messageLink?.run?.isEdit == true && !turnCompleted) pageReadyOk = false
        if (requestMutex.isLocked) {
            runCatching { requestMutex.unlock() }
        }
    }
