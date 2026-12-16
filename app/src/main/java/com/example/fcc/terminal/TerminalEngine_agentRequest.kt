package com.example.fcc.terminal

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType

internal fun buildAgentRequest(
    agent: AgentCliSpec,
    port: Int,
    modelRef: String,
    history: List<Pair<String, String>>,
    proxyAuthEnabled: Boolean,
    proxyAuthToken: String,
): Request {
    val reqUrl = "http://127.0.0.1:$port${agent.wireEndpoint}"
    val jsonMedia = "application/json; charset=utf-8".toMediaType()
    val payload = if (agent.wireEndpoint == "/v1/responses") {
        buildJsonObject {
            put("model", modelRef)
            put("input", history.joinToString("\n\n") { (r, t) -> "$r: $t" })
            put("stream", false)
        }
    } else {
        buildJsonObject {
            put("model", modelRef)
            put("max_tokens", 4096)
            put("stream", false)
            put("messages", buildJsonArray {
                history.forEach { (r, t) ->
                    add(buildJsonObject { put("role", r); put("content", t) })
                }
            })
        }
    }
    val reqBuilder = Request.Builder()
        .url(reqUrl)
        .post(payload.toString().toRequestBody(jsonMedia))
    if (proxyAuthEnabled && proxyAuthToken.isNotBlank()) {
        reqBuilder.header("Authorization", "Bearer $proxyAuthToken")
        reqBuilder.header("x-api-key", proxyAuthToken)
    }
    return reqBuilder.build()
}
