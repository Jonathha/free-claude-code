package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun appendContinuationPrompt(conversation: MutableList<JsonObject>) {
    conversation += buildJsonObject {
        put("role", "user")
        put("content", buildJsonArray {
            add(buildJsonObject {
                put("type", "text")
                put("text", "Continue exatamente de onde parou, sem repetir o trecho já enviado.")
            })
        })
    }
}
