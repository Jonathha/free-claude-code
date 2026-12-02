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
