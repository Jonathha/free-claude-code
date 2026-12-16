package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.CustomProviderDef
import com.example.ui.theme.LocalFccColors

@Composable
internal fun CustomProviderActions(
    providerId: String,
    displayName: String,
    baseUrl: String,
    apiKey: String,
    modelsCsv: String,
    apiFormat: String,
    onSave: (CustomProviderDef) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text("Cancelar")
        }
        Button(
            onClick = {
                val pid = providerId.trim()
                if (pid.isNotEmpty() && baseUrl.isNotBlank()) {
                    onSave(
                        CustomProviderDef(
                            providerId = pid,
                            displayName = displayName.trim().ifBlank { pid },
                            baseUrl = baseUrl.trim(),
                            apiKeys = listOfNotNull(apiKey.trim().takeIf { it.isNotEmpty() }),
                            apiFormat = apiFormat,
                            modelIds = modelsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                        )
                    )
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Text("Adicionar Provedor")
        }
    }
}
