package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun appendContinuationPrompt(conversation: MutableList<JsonObject>, forceFinal: Boolean = false) {
    val blocks = conversation.lastOrNull()?.get("content") as? JsonArray
    val lastText = blocks.orEmpty().filterIsInstance<JsonObject>().lastOrNull {
        (it["type"] as? JsonPrimitive)?.contentOrNull == "text"
    }?.get("text") as? JsonPrimitive
    val notesOnly = lastText?.contentOrNull?.trimEnd()?.endsWith("[[FCC_WORK_END]]") == true
    val instruction = if (forceFinal || notesOnly)
        "Entregue a resposta final agora, começando com [[FCC_FINAL]] em linha própria. Use as notas anteriores como contexto, sem repetir a análise."
    else "Continue exatamente de onde parou, sem repetir o trecho já enviado."
    conversation += buildJsonObject {
        put("role", "user")
        put("content", buildJsonArray {
            add(buildJsonObject {
                put("type", "text")
                put("text", instruction)
            })
        })
    }
}
