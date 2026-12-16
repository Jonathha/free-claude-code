package com.example.fcc.proxy

import com.example.fcc.model.ProviderApiFormat
import okhttp3.Response

internal suspend fun emitInterruptedAnthropicStream(emitLine: suspend (String) -> Unit) {
    emitLine("event: error\ndata: {\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"Resposta do provedor interrompida antes da conclusão.\"}}\n\n")
}

internal suspend fun streamRelay(
    response: Response,
    clientFormat: ClientWireFormat,
    upstreamFormat: ProviderApiFormat,
    requestedModel: String,
    emitLine: suspend (String) -> Unit,
) {
    response.use { resp ->
        val source = resp.body?.source() ?: return
        if ((clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES && upstreamFormat == ProviderApiFormat.ANTHROPIC_MESSAGES) ||
            (clientFormat == ClientWireFormat.OPENAI_CHAT && upstreamFormat == ProviderApiFormat.OPENAI_CHAT) ||
            (clientFormat == ClientWireFormat.GEMINI_NATIVE && upstreamFormat == ProviderApiFormat.GEMINI_NATIVE)
        ) {
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                emitLine(line + "\n")
            }
            return
        }

        if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
            (upstreamFormat == ProviderApiFormat.OPENAI_CHAT || upstreamFormat == ProviderApiFormat.CLOUDFLARE_WORKERS_AI)
        ) {
            OpenAiSseAnthropicRelay(source, requestedModel, emitLine).run()
            return
        }

        if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
            (upstreamFormat == ProviderApiFormat.GEMINI_NATIVE || upstreamFormat == ProviderApiFormat.VERTEX_AI)
        ) {
            GeminiSseAnthropicRelay(source, requestedModel, emitLine).run()
            return
        }

        if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES &&
            upstreamFormat == ProviderApiFormat.OPENAI_CODEX
        ) {
            CodexSseAnthropicRelay(source, requestedModel, emitLine).run()
            return
        }

        val fullText = aggregateStreamText(source)
        emitAggregatedStream(clientFormat, requestedModel, fullText.toString(), emitLine)
    }
}
