package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal fun compactConversationIfNeeded(
    systemPrompt: String,
    toolsSchema: kotlinx.serialization.json.JsonArray,
    messages: List<JsonObject>,
    maxTokensBudget: Int,
): List<JsonObject> {
    val current = messages.toMutableList()
    if (estimateAnthropicTokens(systemPrompt, toolsSchema, current) <= maxTokensBudget) return current

    compactToolResultPayloads(current)
    if (estimateAnthropicTokens(systemPrompt, toolsSchema, current) <= maxTokensBudget) return current

    while (current.size > 6 && estimateAnthropicTokens(systemPrompt, toolsSchema, current) > maxTokensBudget) {
        current.removeAt(1)
    }
    return current
}
