package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelConfigFallbackInput(draft: ModelConfigDraft, availableModels: List<String>) {
    val colors = LocalFccColors.current
    Spacer(modifier = Modifier.height(8.dp))
    ModelRefInputRow(
        label = "Adicionar Fallback (provedor/modelo)",
        value = draft.newFallbackModel,
        onValueChange = { draft.newFallbackModel = it },
        suggestions = availableModels,
        effort = draft.newFallbackEffort,
        effortOptions = ReasoningPreference.routeOptions,
        onEffortChange = { draft.newFallbackEffort = it },
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Chave #:", style = MaterialTheme.typography.bodySmall, color = colors.muted)
            listOf(1, 2, 3, 4).forEach { kNum ->
                FilterChip(
                    selected = draft.newFallbackKeyNum == kNum,
                    onClick = { draft.newFallbackKeyNum = kNum },
                    label = { Text("#$kNum") },
                )
            }
        }
        OutlinedButton(
            onClick = {
                val clean = draft.newFallbackModel.trim()
                if (clean.isNotEmpty()) {
                    draft.fallbacks.add(
                        ModelFallbackEntry(
                            model = clean,
                            reasoning = draft.newFallbackEffort,
                            apiKeyNumber = draft.newFallbackKeyNum,
                        )
                    )
                    draft.newFallbackModel = ""
                }
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("add_fallback_button"),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Adicionar")
        }
    }
}
