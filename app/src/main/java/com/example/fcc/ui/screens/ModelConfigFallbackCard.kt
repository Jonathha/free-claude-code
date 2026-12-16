package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import com.example.fcc.ui.components.FccSectionCard

@Composable
internal fun ModelConfigFallbackCard(draft: ModelConfigDraft, availableModels: List<String>) {
    val fallbacks = draft.fallbacks
    FccSectionCard(
        title = "Modelos de Reserva / Fallback (${fallbacks.size})",
        subtitle = "Tentados em ordem automaticamente em erros 429 / 5xx",
    ) {
        fallbacks.forEachIndexed { idx, entry ->
            ModelConfigFallbackRow(fallbacks, idx, entry)
        }
        ModelConfigFallbackInput(draft, availableModels)
    }
}
