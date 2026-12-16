package com.example.fcc.auth

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun emitAnthropicErrorEvent(message: String, emitLine: suspend (String) -> Unit) {
        val errObj = buildJsonObject {
            put("type", "error")
            put("error", buildJsonObject {
                put("type", "api_error")
                put("message", message)
            })
        }
        emitLine("event: error\ndata: $errObj\n\n")
}

internal fun deepSeekErrorHttpStatus(error: DeepSeekStreamEvent.Error): Int {
    if (error.isAuthError) return 401
    if (isDeepSeekVerificationRequired(error.message)) return 403
    if (isDeepSeekFileTransportError(error.message)) return 409
    return Regex("""\bHTTP\s+(401|403|429)\b""")
        .find(error.message)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 502
}

internal fun isDeepSeekVerificationRequired(message: String): Boolean =
    message.contains("CHALLENGE_REQUIRED", ignoreCase = true)

internal fun isDeepSeekFileTransportError(message: String): Boolean = message.startsWith("FCC_FILE:")
