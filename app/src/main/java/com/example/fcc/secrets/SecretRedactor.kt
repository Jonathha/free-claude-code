package com.example.fcc.secrets

import java.net.URLEncoder

class SecretRedactor(private val store: SecretStore) {
    fun redact(text: String): String = snapshot()(text)

    internal fun snapshot(): (String) -> String {
        val variants = store.secretValues().flatMap { (_, value) ->
            if (value.isEmpty()) emptyList()
            else {
                val bytes = value.toByteArray(Charsets.UTF_8)
                buildSet {
                    add(value)
                    add(URLEncoder.encode(value, Charsets.UTF_8.name()))
                    if (value.length >= 4) {
                        add(SecretText.base64(bytes))
                        add(SecretText.base64(bytes, urlSafe = true, pad = false))
                        add(SecretText.base64(bytes, urlSafe = true, pad = true))
                    }
                }
            }
        }.distinct().sortedByDescending { it.length }

        return { text ->
            var result = text
            variants.forEach { value ->
                if (value.isNotEmpty()) result = result.replace(value, REDACTED)
            }
            result
        }
    }

    companion object {
        const val REDACTED = "[REDACTED]"
    }
}
