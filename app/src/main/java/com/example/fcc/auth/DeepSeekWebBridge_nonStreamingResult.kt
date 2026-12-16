package com.example.fcc.auth

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.AttemptResult
import com.example.fcc.proxy.ClientWireFormat
import com.example.fcc.proxy.DeepSeekWebSseRelay
import com.example.fcc.proxy.ProxyDispatchResult
import com.example.fcc.proxy.anthropicToClient
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal fun buildDeepSeekNonStreamingSuccess(
    sink: DeepSeekWebSseRelay,
    clientFormat: ClientWireFormat,
    target: ModelTarget,
    requestedModel: String,
): AttemptResult {
    val blocks = buildJsonArray {
        val th = sink.collectedThinking.toString()
        if (th.isNotBlank()) {
            add(buildJsonObject {
                put("type", "thinking")
                put("thinking", th)
            })
        }
        add(buildJsonObject {
            put("type", "text")
            put("text", sink.collectedText.toString())
        })
    }
    val asAnthropic = buildJsonObject {
        put("id", "msg_${UUID.randomUUID().toString().take(16)}")
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", blocks)
        put("stop_reason", "end_turn")
        put("stop_sequence", JsonNull)
        put("usage", buildJsonObject {
            put("input_tokens", 0)
            put("output_tokens", (sink.collectedText.length / 4).coerceAtLeast(1))
        })
    }
    val body = anthropicToClient(clientFormat, asAnthropic, requestedModel)
    return AttemptResult.Success(
        ProxyDispatchResult.JsonSuccess(200, body, target.providerId, target.modelId)
    )
}
