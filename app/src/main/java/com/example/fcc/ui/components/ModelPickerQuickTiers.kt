package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelPickerQuickTiers(tiers: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val colors = LocalFccColors.current
    Spacer(Modifier.height(12.dp))
    Text("Atalhos rápidos", style = MaterialTheme.typography.labelLarge, color = colors.muted)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tiers.forEach { (label, ref) ->
            FilterChip(
                selected = selected == ref, onClick = { onSelect(ref) },
                label = { Text("$label: ${ref.substringAfter('/')}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.accentMuted, selectedLabelColor = colors.accent,
                ),
            )
        }
    }
    Spacer(Modifier.height(10.dp))
}
