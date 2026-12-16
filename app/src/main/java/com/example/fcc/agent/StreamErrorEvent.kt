package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun StreamAccumulator.handleStreamError(evt: JsonObject) {
    val errMsg = (evt["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
        ?: "Erro no streaming do provedor."
    errorMessage = errMsg
    stopReason = "error"
}
