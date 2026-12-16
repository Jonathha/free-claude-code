package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun applyCodexReasoning(
    out: MutableMap<String, JsonElement>,
    req: JsonObject,
    target: ModelTarget,
) {
    val model = target.modelId.lowercase()
    val modern = model.startsWith("gpt-6") || model.startsWith("gpt-5.6")
    val known = model.startsWith("gpt-5") || modern
    val selected = agentNativeEffort(target, req, known, modern, modern)
    val effort = if (selected == "off" && model.startsWith("gpt-6") &&
        isBuiltInAgentEffortRequest(req)) "low" else selected
    if (effort != null && effort != "off") {
        out["reasoning"] = buildJsonObject {
            put("effort", effort)
            put("summary", "auto")
        }
    } else if (effort == "off") {
        out["reasoning"] = buildJsonObject { put("effort", "none") }
    }
}
