package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun applyAdminConfigJson(
    configStore: SecureConfigStore,
    logBuffer: ProxyLogBuffer,
    payload: JsonObject,
    advanceRevision: () -> Unit,
): JsonObject {
    val values = (payload["values"] as? JsonObject) ?: JsonObject(emptyMap())
    val customMut = payload["custom_provider"] as? JsonObject
    val updated = configStore.update { cur ->
        var next = cur
        values.forEach { (k, v) -> next = applyAdminConfigField(next, k, v) }
        if (customMut != null) {
            next = applyAdminCustomProviderMutation(next, customMut)
        }
        next
    }
    advanceRevision()
    logBuffer.info("AdminAPI", "Applied configuration update (${values.size} fields)")
    return buildJsonObject {
        put("ok", true)
        put("restart", buildJsonObject {
            put("required", false)
            put("automatic", false)
            put("fields", JsonArray(emptyList()))
            put("port", updated.port)
        })
        put("credential_checks", buildJsonObject {})
    }
}
