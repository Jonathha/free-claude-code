package com.example.fcc.secrets

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class PendingSecretRequest(
    val id: String,
    val spec: SecretRequestSpec,
)

sealed interface SecretRequestOutcome {
    data class Saved(val names: List<String>) : SecretRequestOutcome
    object Cancelled : SecretRequestOutcome
}

class SecretBroker(private val store: SecretStore) {
    private val lock = Any()
    private val _pending = MutableStateFlow<PendingSecretRequest?>(null)
    val pending: StateFlow<PendingSecretRequest?> = _pending.asStateFlow()

    private var completion: CompletableDeferred<SecretRequestOutcome>? = null

    fun contains(name: String): Boolean = store.get(name) != null

    fun hasStoredSecrets(): Boolean = store.metas().isNotEmpty()

    suspend fun request(spec: SecretRequestSpec): SecretRequestOutcome {
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<SecretRequestOutcome>()
        synchronized(lock) {
            check(completion == null) { "Já existe uma solicitação de credencial em andamento." }
            completion = deferred
            _pending.value = PendingSecretRequest(requestId, spec)
        }
        return try {
            deferred.await()
        } finally {
            synchronized(lock) {
                if (completion === deferred) {
                    completion = null
                    _pending.value = null
                }
            }
        }
    }

    fun submit(requestId: String, values: Map<String, String>): Boolean {
        val current = _pending.value ?: return false
        if (current.id != requestId) return false

        val entries = mutableListOf<StoredSecret>()
        for (field in current.spec.fields) {
            val raw = values[field.name].orEmpty()
            if (raw.isEmpty()) {
                if (field.optional) continue
                return false
            }
            if (raw.length < field.minLength || raw.length > field.maxLength) return false
            if (raw.length + field.prefix.length > SECRET_MAX_VALUE_LENGTH) return false
            if (!matchesCharset(raw, field.charset)) return false
            entries += StoredSecret(
                name = field.name,
                value = raw,
                prefix = field.prefix,
                secret = field.secret,
                hosts = current.spec.hosts,
                allowShell = false,
                label = field.label,
                updatedAtMs = System.currentTimeMillis(),
            )
        }
        if (entries.isEmpty()) return false

        return synchronized(lock) {
            if (_pending.value?.id != requestId) return@synchronized false
            val waiter = completion?.takeUnless { it.isCompleted } ?: return@synchronized false
            runCatching {
                store.putAll(entries)
                _pending.value = null
                waiter.complete(SecretRequestOutcome.Saved(entries.map { it.name }))
            }.getOrDefault(false)
        }
    }

    fun cancel(requestId: String): Boolean = synchronized(lock) {
        if (_pending.value?.id != requestId) return@synchronized false
        if (completion?.complete(SecretRequestOutcome.Cancelled) != true) return@synchronized false
        true
    }

    internal fun addLocalCredential(name: String, host: String, value: String): String? {
        val entry = try {
            localVaultCredential(name, host, value)
        } catch (error: IllegalArgumentException) {
            return error.message ?: "Preencha os dados da credencial."
        }
        return synchronized(lock) {
            runCatching {
                if (store.get(entry.name) != null) return@synchronized "Já existe uma credencial com esse nome."
                if (_pending.value?.spec?.fields?.any { it.name == entry.name } == true) {
                    return@synchronized "Esse nome está numa solicitação pendente do agente."
                }
                store.putAll(listOf(entry))
                null
            }.getOrElse { "Não foi possível salvar a credencial no cofre." }
        }
    }

    private fun matchesCharset(value: String, charset: SecretCharset): Boolean = when (charset) {
        SecretCharset.ANY -> true
        SecretCharset.ALNUM -> value.all { it.isLetterOrDigit() }
        SecretCharset.HEX -> value.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }
        SecretCharset.BASE64 -> value.all {
            it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '='
        }
        SecretCharset.URL_SAFE -> value.all {
            it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' || it == '~'
        }
        SecretCharset.DIGITS -> value.all { it in '0'..'9' }
    }
}
