package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ProviderCatalog
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildFccOpenAiModelsList(configStore: SecureConfigStore): JsonObject {
    val cfg = configStore.current()
    val now = System.currentTimeMillis() / 1000L
    val ids = linkedSetOf(
        "claude-sonnet-4-6",
        "claude-opus-4-6",
        "claude-haiku-4-5",
        cfg.model,
    )
    ids.addAll(cfg.allModelRefs())
    return buildJsonObject {
        put("object", "list")
        put("data", buildJsonArray {
            ids.forEach { id ->
                val owner = id.substringBefore('/', "fcc")
                add(buildJsonObject {
                    put("id", id)
                    put("object", "model")
                    put("created", now)
                    put("owned_by", if (ProviderCatalog.byId(owner) != null) owner else "fcc")
                })
            }
        })
    }
}
