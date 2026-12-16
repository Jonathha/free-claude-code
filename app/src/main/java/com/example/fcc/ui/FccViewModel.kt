package com.example.fcc.ui

import android.app.Application

class FccViewModel(application: Application) : FccViewModelMessaging(application) {
    internal val pendingCredentialOperations = runtime.credentialGate.pending

    internal fun resolveCredentialOperation(conversationId: String, requestId: String, approved: Boolean) {
        if (activeConversationId.value == conversationId) {
            runtime.credentialGate.resolve(conversationId, requestId, approved)
        }
    }

    override fun onCleared() {
        super.onCleared()
        devicePollJob?.cancel()
        runtime.webAuthManager.stopCallbackServer()
    }
}
