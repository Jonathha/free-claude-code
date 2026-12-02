package com.example.fcc.proxy

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal suspend fun emitAggregatedStream(
    clientFormat: ClientWireFormat,
    requestedModel: String,
    fullText: String,
    emitLine: suspend (String) -> Unit,
) {
    when (clientFormat) {
        ClientWireFormat.OPENAI_CHAT -> {
            val chunk = buildJsonObject {
                put("id", "chatcmpl_${UUID.randomUUID().toString().take(12)}")
                put("object", "chat.completion.chunk")
                put("created", System.currentTimeMillis() / 1000L)
                put("model", requestedModel)
                put("choices", kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject {
                        put("index", 0)
                        put("delta", buildJsonObject {
                            put("role", "assistant")
                            put("content", fullText)
                        })
                        put("finish_reason", "stop")
                    })
                })
            }
            emitLine("data: $chunk\n\n")
            emitLine("data: [DONE]\n\n")
        }
        ClientWireFormat.OPENAI_RESPONSES -> {
            val respObj = buildJsonObject {
                put("id", "resp_${UUID.randomUUID().toString().take(12)}")
                put("status", "completed")
                put("output_text", fullText)
            }
            emitLine("event: response.output_text.delta\ndata: ${buildJsonObject { put("delta", fullText) }}\n\n")
            emitLine("event: response.completed\ndata: ${buildJsonObject { put("response", respObj) }}\n\n")
        }
        else -> {
            val anth = buildJsonObject {
                put("id", "msg_${UUID.randomUUID().toString().take(12)}")
                put("model", requestedModel)
                put("stop_reason", "end_turn")
                put("content", kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject { put("type", "text"); put("text", fullText) })
                })
            }
            emitLine(WireTranslators.emitAnthropicSseFromComplete(anth))
        }
    }
}
