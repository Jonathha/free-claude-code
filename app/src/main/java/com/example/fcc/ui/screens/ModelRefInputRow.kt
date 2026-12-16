package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelRefInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    effort: ReasoningPreference,
    effortOptions: List<ReasoningPreference>,
    onEffortChange: (ReasoningPreference) -> Unit,
) {
    val colors = LocalFccColors.current
    var showMenu by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { showMenu = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Escolher")
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    suggestions.take(25).forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                onValueChange(s)
                                showMenu = false
                            },
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            effortOptions.forEach { opt ->
                FilterChip(
                    selected = effort == opt,
                    onClick = { onEffortChange(opt) },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}
