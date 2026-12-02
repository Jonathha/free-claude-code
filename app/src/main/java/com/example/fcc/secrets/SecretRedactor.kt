package com.example.fcc.secrets

class SecretRedactor(private val store: SecretStore) {
    fun redact(text: String): String {
        var result = text
        store.secretValues().forEach { (_, value) ->
            if (value.isNotEmpty()) result = result.replace(value, REDACTED)
        }
        return result
    }

    companion object {
        const val REDACTED = "[REDACTED]"
    }
}
