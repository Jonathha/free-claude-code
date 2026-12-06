package com.example.fcc.secrets

import java.net.URI
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class PendingCredentialOperation(
    val id: String,
    val conversationId: String,
    val method: String?,
    val destination: String?,
    val credentialNames: List<String>,
    val preview: String?,
)

/** One decision resumes one suspended invocation; no reusable capability reaches the model. */
internal class CredentialOperationGate {
    private data class Waiting(
        val operation: PendingCredentialOperation,
        val decision: CompletableDeferred<Boolean> = CompletableDeferred(),
    )

    private val lock = Any()
    private val waiting = linkedMapOf<String, Waiting>()
    private val _pending = MutableStateFlow<List<PendingCredentialOperation>>(emptyList())
    val pending: StateFlow<List<PendingCredentialOperation>> = _pending.asStateFlow()

    suspend fun authorize(
        conversationId: String, method: String, destination: String, credentialNames: Set<String>,
        preview: String? = null,
    ): Boolean {
        val uri = runCatching { URI(destination) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.rawUserInfo != null ||
            uri.rawFragment != null || uri.port !in listOf(-1, 443) || method !in HTTP_METHODS ||
            credentialNames.isEmpty() || credentialNames.any { !CREDENTIAL_NAME.matches(it) }) return false
        return awaitDecision(conversationId, method, "https://$host", credentialNames.sorted(), preview)
    }

    suspend fun authorizeListing(conversationId: String): Boolean =
        awaitDecision(conversationId, null, null, emptyList(), null)

    fun resolve(conversationId: String, id: String, approved: Boolean): Boolean {
        val request = synchronized(lock) {
            val candidate = waiting[id] ?: return false
            if (candidate.operation.conversationId != conversationId) return false
            waiting.remove(id)
            publishPending()
            candidate
        }
        return request.decision.complete(approved)
    }

    private suspend fun awaitDecision(
        conversationId: String, method: String?, destination: String?, credentialNames: List<String>,
        preview: String?,
    ): Boolean {
        if (conversationId.isBlank()) return false
        val id = UUID.randomUUID().toString()
        val request = Waiting(PendingCredentialOperation(id, conversationId, method, destination, credentialNames, preview))
        synchronized(lock) {
            waiting[id] = request
            publishPending()
        }
        return try {
            request.decision.await()
        } finally {
            synchronized(lock) {
                if (waiting.remove(id) != null) publishPending()
            }
            request.decision.cancel()
        }
    }

    private fun publishPending() { _pending.value = waiting.values.map { it.operation } }

    private companion object {
        val HTTP_METHODS = setOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE")
        val CREDENTIAL_NAME = Regex("[A-Z][A-Z0-9_]{0,63}")
    }
}
