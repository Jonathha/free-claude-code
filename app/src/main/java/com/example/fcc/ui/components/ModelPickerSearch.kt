package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
internal fun ModelPickerSearch(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        placeholder = { Text("Buscar provedor ou modelo...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("model_picker_search"),
    )
}
