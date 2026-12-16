package com.example.fcc.proxy

import com.example.fcc.model.ProviderApiFormat
import kotlinx.serialization.json.JsonObject

internal fun convertNonStreamingResponse(
    clientFormat: ClientWireFormat,
    upstreamFormat: ProviderApiFormat,
    rawBody: String,
    requestedModel: String,
): JsonObject {
    if (upstreamFormat == ProviderApiFormat.OPENAI_CODEX) {
        val asAnth = WireTranslators.codexSseToAnthropicResponse(rawBody, requestedModel)
        return anthropicToClient(clientFormat, asAnth, requestedModel)
    }
    val parsed = WireTranslators.parseObject(rawBody)
    val asAnthropic = when (upstreamFormat) {
        ProviderApiFormat.ANTHROPIC_MESSAGES -> parsed
        ProviderApiFormat.GEMINI_NATIVE, ProviderApiFormat.VERTEX_AI ->
            WireTranslators.geminiToAnthropicResponse(parsed, requestedModel)
        else -> WireTranslators.openAiChatToAnthropicResponse(parsed, requestedModel)
    }
    return anthropicToClient(clientFormat, asAnthropic, requestedModel)
}

internal fun anthropicToClient(
    clientFormat: ClientWireFormat,
    asAnthropic: JsonObject,
    requestedModel: String,
): JsonObject = when (clientFormat) {
    ClientWireFormat.ANTHROPIC_MESSAGES -> asAnthropic
    ClientWireFormat.OPENAI_CHAT ->
        WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnthropic, requestedModel)
    ClientWireFormat.OPENAI_RESPONSES -> {
        val chat = WireTranslators.anthropicToOpenAiChatFromAnthropicResponse(asAnthropic, requestedModel)
        WireTranslators.openAiChatToResponses(chat, requestedModel)
    }
    ClientWireFormat.GEMINI_NATIVE -> WireTranslators.anthropicResponseToGemini(asAnthropic)
}
