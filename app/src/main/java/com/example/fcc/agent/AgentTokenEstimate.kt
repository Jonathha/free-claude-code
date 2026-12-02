package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.example.fcc.proxy.WireTranslators

internal fun estimateAnthropicTokens(
    systemPrompt: String,
    toolsSchema: JsonArray,
    messages: List<JsonObject>,
): Int {
    val probe = buildJsonObject {
        put("system", systemPrompt)
        put("tools", toolsSchema)
        put("messages", JsonArray(messages))
    }
    return WireTranslators.countAnthropicTokens(probe)
}
