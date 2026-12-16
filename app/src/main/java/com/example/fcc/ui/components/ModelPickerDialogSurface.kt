package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelPickerDialogSurface(
    search: String, onSearch: (String) -> Unit, tiers: List<Pair<String, String>>, models: List<String>,
    selectedModel: String, onModelSelected: (String) -> Unit, effort: ReasoningPreference,
    onEffortSelected: (ReasoningPreference) -> Unit, onDismiss: () -> Unit, onConfirm: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        shape = RoundedCornerShape(16.dp), color = colors.panel,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            ModelPickerHeader(onDismiss)
            Spacer(Modifier.height(10.dp))
            ModelPickerSearch(search, onSearch)
            ModelPickerQuickTiers(tiers, selectedModel, onModelSelected)
            HorizontalDivider(color = colors.line)
            ModelPickerModelList(models, selectedModel, onModelSelected)
            HorizontalDivider(color = colors.line)
            ModelPickerEffort(effort, onEffortSelected)
            ModelPickerActions(onDismiss, onConfirm)
        }
    }
}
