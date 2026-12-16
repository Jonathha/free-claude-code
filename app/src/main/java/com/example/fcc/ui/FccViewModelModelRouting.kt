package com.example.fcc.ui

import android.app.Application
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference

open class FccViewModelModelRouting(application: Application) : FccViewModelRuntimeSettings(application) {

    fun updateModelRouting(
        defaultModel: String,
        fableModel: String?,
        opusModel: String?,
        sonnetModel: String?,
        haikuModel: String?,
        reasoningPolicy: ReasoningPreference,
        reasoningFable: ReasoningPreference,
        reasoningOpus: ReasoningPreference,
        reasoningSonnet: ReasoningPreference,
        reasoningHaiku: ReasoningPreference,
        fallbacks: List<ModelFallbackEntry>,
        enableWebTools: Boolean,
        allowPrivateNet: Boolean,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                model = defaultModel.trim().ifBlank { cur.model },
                modelFable = fableModel?.trim()?.takeIf { it.isNotEmpty() },
                modelOpus = opusModel?.trim()?.takeIf { it.isNotEmpty() },
                modelSonnet = sonnetModel?.trim()?.takeIf { it.isNotEmpty() },
                modelHaiku = haikuModel?.trim()?.takeIf { it.isNotEmpty() },
                reasoningPolicy = reasoningPolicy,
                reasoningFable = reasoningFable,
                reasoningOpus = reasoningOpus,
                reasoningSonnet = reasoningSonnet,
                reasoningHaiku = reasoningHaiku,
                modelFallbacks = fallbacks,
                enableWebServerTools = enableWebTools,
                webFetchAllowPrivateNetworks = allowPrivateNet,
            )
        }
        runtime.logBuffer.info("Models", "Roteamento atualizado -> $defaultModel")
        _statusBanner.value = "Configuração de modelos salva"
    }

    fun quickSelectModelAndEffort(modelRef: String, effort: ReasoningPreference) {
        runtime.configStore.update { cur ->
            cur.copy(
                model = modelRef.trim().ifBlank { cur.model },
                reasoningPolicy = effort,
            )
        }
        runtime.logBuffer.info("Models", "Modelo ativo trocado para $modelRef (effort=${effort.wireValue})")
        _statusBanner.value = "Modelo ativo: ${modelRef.substringAfter('/')} (${effort.label})"
    }
}
