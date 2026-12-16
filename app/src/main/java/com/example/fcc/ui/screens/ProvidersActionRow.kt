package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProvidersActionRow(
    refreshingAll: Boolean,
    onRefreshAllModels: () -> Unit,
    onAddCustom: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onRefreshAllModels,
            enabled = !refreshingAll,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("refresh_models_button"),
        ) {
            if (refreshingAll) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("Atualizar Modelos", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = onAddCustom,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_custom_provider_button"),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Provedor Extra", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
