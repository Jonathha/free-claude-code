package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.ui.components.FccSectionCard

@Composable
internal fun ModelConfigRoutesCard(draft: ModelConfigDraft, availableModels: List<String>) {
    FccSectionCard(
        title = "Modelos e Rotas por Nível",
        subtitle = "Define rotas padrão, fable, opus, sonnet e haiku",
    ) {
        ModelRefInputRow(
            label = "Padrão (MODEL)",
            value = draft.default.model,
            onValueChange = { draft.default.model = it },
            suggestions = availableModels,
            effort = draft.default.effort,
            effortOptions = ReasoningPreference.rootOptions,
            onEffortChange = { draft.default.effort = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        ModelRefInputRow(
            label = "Fable (Opcional)",
            value = draft.fable.model,
            onValueChange = { draft.fable.model = it },
            suggestions = availableModels,
            effort = draft.fable.effort,
            effortOptions = ReasoningPreference.routeOptions,
            onEffortChange = { draft.fable.effort = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        ModelRefInputRow(
            label = "Opus (Opcional)",
            value = draft.opus.model,
            onValueChange = { draft.opus.model = it },
            suggestions = availableModels,
            effort = draft.opus.effort,
            effortOptions = ReasoningPreference.routeOptions,
            onEffortChange = { draft.opus.effort = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        ModelRefInputRow(
            label = "Sonnet (Opcional)",
            value = draft.sonnet.model,
            onValueChange = { draft.sonnet.model = it },
            suggestions = availableModels,
            effort = draft.sonnet.effort,
            effortOptions = ReasoningPreference.routeOptions,
            onEffortChange = { draft.sonnet.effort = it },
        )
        Spacer(modifier = Modifier.height(10.dp))
        ModelRefInputRow(
            label = "Haiku (Opcional)",
            value = draft.haiku.model,
            onValueChange = { draft.haiku.model = it },
            suggestions = availableModels,
            effort = draft.haiku.effort,
            effortOptions = ReasoningPreference.routeOptions,
            onEffortChange = { draft.haiku.effort = it },
        )
    }
}
