package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray

internal fun applyAdminModelField(cfg: FccConfig, key: String, el: JsonElement, strVal: String?): FccConfig? =
    when (key) {
        "MODEL" -> cfg.copy(model = strVal?.takeIf { it.isNotBlank() } ?: cfg.model)
        "MODEL_FABLE" -> cfg.copy(modelFable = strVal?.takeIf { it.isNotBlank() })
        "MODEL_OPUS" -> cfg.copy(modelOpus = strVal?.takeIf { it.isNotBlank() })
        "MODEL_SONNET" -> cfg.copy(modelSonnet = strVal?.takeIf { it.isNotBlank() })
        "MODEL_HAIKU" -> cfg.copy(modelHaiku = strVal?.takeIf { it.isNotBlank() })
        "MODEL_FALLBACKS" -> {
            val arr = when (el) {
                is JsonArray -> el
                else -> runCatching { WireTranslators.json.parseToJsonElement(strVal ?: "[]").jsonArray }.getOrNull()
            }
            val parsed = arr?.mapNotNull { item ->
                val o = item as? JsonObject ?: return@mapNotNull null
                val m = o["model"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
                if (m.isEmpty()) return@mapNotNull null
                ModelFallbackEntry(
                    model = m,
                    reasoning = ReasoningPreference.fromWire(o["reasoning"]?.jsonPrimitiveOrNull()?.contentOrNull),
                    apiKeyNumber = o["api_key_number"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1,
                )
            }.orEmpty()
            cfg.copy(modelFallbacks = parsed)
        }
        "REASONING_POLICY" -> cfg.copy(reasoningPolicy = ReasoningPreference.fromWire(strVal))
        "REASONING_FABLE" -> cfg.copy(reasoningFable = ReasoningPreference.fromWire(strVal))
        "REASONING_OPUS" -> cfg.copy(reasoningOpus = ReasoningPreference.fromWire(strVal))
        "REASONING_SONNET" -> cfg.copy(reasoningSonnet = ReasoningPreference.fromWire(strVal))
        "REASONING_HAIKU" -> cfg.copy(reasoningHaiku = ReasoningPreference.fromWire(strVal))
        else -> null
    }
