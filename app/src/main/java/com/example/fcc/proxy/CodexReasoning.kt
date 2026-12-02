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
    val effort = resolveEffortString(target.reasoning, req)
    if (effort != null && effort != "off") {
        out["reasoning"] = buildJsonObject {
            put("effort", effort)
            put("summary", "auto")
        }
    } else if (effort == "off") {
        out["reasoning"] = buildJsonObject { put("effort", "none") }
    }
}
