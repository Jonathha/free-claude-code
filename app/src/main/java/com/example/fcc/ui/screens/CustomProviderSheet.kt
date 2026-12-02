package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.CustomProviderDef
import com.example.ui.theme.LocalFccColors

@Composable
internal fun CustomProviderSheet(onSave: (CustomProviderDef) -> Unit, onClose: () -> Unit) {
    var providerId by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var modelsCsv by remember { mutableStateOf("") }
    var apiFormat by remember { mutableStateOf("openai_chat") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Adicionar Provedor Customizado", style = MaterialTheme.typography.titleLarge, color = LocalFccColors.current.textStrong)
        CustomProviderForm(
            providerId = providerId, onProviderIdChange = { providerId = it.lowercase().replace(" ", "_") },
            displayName = displayName, onDisplayNameChange = { displayName = it },
            baseUrl = baseUrl, onBaseUrlChange = { baseUrl = it },
            apiKey = apiKey, onApiKeyChange = { apiKey = it },
            modelsCsv = modelsCsv, onModelsCsvChange = { modelsCsv = it },
            apiFormat = apiFormat, onApiFormatChange = { apiFormat = it },
        )
        CustomProviderActions(providerId, displayName, baseUrl, apiKey, modelsCsv, apiFormat, onSave, onClose)
    }
}
