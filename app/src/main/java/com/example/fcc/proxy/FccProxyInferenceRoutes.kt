package com.example.fcc.proxy

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun Route.installFccProxyInferenceRoutes(access: FccProxyAccess, inference: FccProxyInference) {
    post("/v1/messages") {
        if (!access.verifyProxyAuth(call)) return@post
        inference.handleInference(call, ClientWireFormat.ANTHROPIC_MESSAGES, modelOverride = null, forceStream = null)
    }

    post("/v1/messages/count_tokens") {
        if (!access.verifyProxyAuth(call)) return@post
        val raw = call.receiveText()
        val req = runCatching { WireTranslators.parseObject(raw) }.getOrNull()
        if (req == null) {
            call.respondFccProxyError(HttpStatusCode.BadRequest, "Invalid JSON body")
            return@post
        }
        val count = WireTranslators.countAnthropicTokens(req)
        call.respondFccProxyJson(HttpStatusCode.OK, buildJsonObject { put("input_tokens", count) })
    }

    post("/v1/chat/completions") {
        if (!access.verifyProxyAuth(call)) return@post
        inference.handleInference(call, ClientWireFormat.OPENAI_CHAT, modelOverride = null, forceStream = null)
    }

    post("/v1/responses") {
        if (!access.verifyProxyAuth(call)) return@post
        inference.handleInference(call, ClientWireFormat.OPENAI_RESPONSES, modelOverride = null, forceStream = null)
    }

    post("/v1/models/{resource...}") {
        if (!access.verifyProxyAuth(call)) return@post
        inference.handleGeminiEndpoint(call)
    }

    post("/v1beta/models/{resource...}") {
        if (!access.verifyProxyAuth(call)) return@post
        inference.handleGeminiEndpoint(call)
    }
}
