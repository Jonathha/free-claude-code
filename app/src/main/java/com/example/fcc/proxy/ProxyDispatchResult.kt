package com.example.fcc.proxy

import kotlinx.serialization.json.JsonObject

sealed interface ProxyDispatchResult {
    data class JsonSuccess(
        val statusCode: Int,
        val body: JsonObject,
        val providerId: String,
        val modelId: String,
    ) : ProxyDispatchResult

    data class SseSuccess(
        val providerId: String,
        val modelId: String,
        val writeSse: suspend (emitLine: suspend (String) -> Unit) -> Unit,
    ) : ProxyDispatchResult

    data class Failure(
        val statusCode: Int,
        val message: String,
        val targetRef: String? = null,
        val contextLimitTargetRef: String? = null,
    ) : ProxyDispatchResult
}
