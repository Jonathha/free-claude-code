package com.example.fcc.secrets

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

internal class CredentialConversationContext(
    val conversationId: String,
    val runId: String,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<CredentialConversationContext>
}
