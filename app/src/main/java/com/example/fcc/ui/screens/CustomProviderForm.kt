package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable

@Composable
internal fun CustomProviderForm(
    providerId: String,
    onProviderIdChange: (String) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    modelsCsv: String,
    onModelsCsvChange: (String) -> Unit,
    apiFormat: String,
    onApiFormatChange: (String) -> Unit,
) {
    CustomProviderField(providerId, onProviderIdChange, "ID do Provedor (ex.: meu_gateway)")
    CustomProviderField(displayName, onDisplayNameChange, "Nome de Exibição")
    CustomProviderField(baseUrl, onBaseUrlChange, "URL Base (OpenAI / Anthropic)")
    CustomProviderField(apiKey, onApiKeyChange, "Chave de API")
    CustomProviderField(modelsCsv, onModelsCsvChange, "IDs dos Modelos (separados por vírgula)")
    CustomProviderFormatRow(apiFormat, onApiFormatChange)
}
