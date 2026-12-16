package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelPickerEffort(selected: ReasoningPreference, onSelect: (ReasoningPreference) -> Unit) {
    val colors = LocalFccColors.current
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Tune, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Nível de raciocínio", style = MaterialTheme.typography.labelLarge, color = colors.textStrong)
    }
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ReasoningPreference.rootOptions.forEach { option ->
            FilterChip(
                selected = selected == option, onClick = { onSelect(option) }, label = { Text(option.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.accentMuted, selectedLabelColor = colors.accent,
                ),
            )
        }
    }
}
