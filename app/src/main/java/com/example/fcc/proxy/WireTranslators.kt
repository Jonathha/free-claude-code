package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

object WireTranslators {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val geminiThoughtSignatures = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 128
        }
    )

    fun recordGeminiThoughtSignature(toolUseId: String, signature: String?) {
        if (toolUseId.isNotBlank() && !signature.isNullOrBlank()) {
            geminiThoughtSignatures[toolUseId] = signature
        }
    }

    fun getGeminiThoughtSignature(toolUseId: String): String? =
        if (toolUseId.isBlank()) null else geminiThoughtSignatures[toolUseId]

    fun JsonElement.jsonPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

    fun parseObject(raw: String): JsonObject = json.parseToJsonElement(raw).jsonObject

    fun countAnthropicTokens(req: JsonObject): Int = countAnthropicTokensImpl(req)
    fun anthropicToOpenAiChat(req: JsonObject, target: ModelTarget): JsonObject = anthropicToOpenAiChatImpl(req, target)
    fun openAiChatToAnthropicResponse(openAiResp: JsonObject, requestedModel: String): JsonObject = openAiChatToAnthropicResponseImpl(openAiResp, requestedModel)
    fun anthropicToGemini(req: JsonObject, target: ModelTarget): JsonObject = anthropicToGeminiImpl(req, target)
    fun geminiToAnthropicResponse(gemResp: JsonObject, requestedModel: String): JsonObject = geminiToAnthropicResponseImpl(gemResp, requestedModel)
    fun openAiChatToGemini(req: JsonObject, target: ModelTarget): JsonObject = openAiChatToGeminiImpl(req, target)
    fun geminiToOpenAiChatResponse(gemResp: JsonObject, requestedModel: String): JsonObject = geminiToOpenAiChatResponseImpl(gemResp, requestedModel)
    fun openAiResponsesToOpenAiChat(req: JsonObject, target: ModelTarget): JsonObject = openAiResponsesToOpenAiChatImpl(req, target)
    fun openAiChatToResponses(chatResp: JsonObject, requestedModel: String): JsonObject = openAiChatToResponsesImpl(chatResp, requestedModel)
    fun anthropicToOpenAiChatFromAnthropicResponse(anthResp: JsonObject, requestedModel: String): JsonObject = anthropicToOpenAiChatFromAnthropicResponseImpl(anthResp, requestedModel)
    fun anthropicResponseToGemini(anthResp: JsonObject): JsonObject = anthropicResponseToGeminiImpl(anthResp)
    fun emitAnthropicSseFromComplete(anthResp: JsonObject): String = emitAnthropicSseFromCompleteImpl(anthResp)
    fun anthropicToCodexResponses(req: JsonObject, target: ModelTarget): JsonObject = anthropicToCodexResponsesImpl(req, target)
    fun codexSseToAnthropicResponse(rawSse: String, requestedModel: String): JsonObject = codexSseToAnthropicResponseImpl(rawSse, requestedModel)
}
