package com.example.fcc.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun RowScope.GeminiKeyInputField(apiKeyInput: String, onKeyChange: (String) -> Unit) {
    OutlinedTextField(
        value = apiKeyInput,
        onValueChange = onKeyChange,
        placeholder = { Text("Cole sua chave (AIza...)") },
        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
        singleLine = true,
        textStyle = MonoTextStyle,
        modifier = Modifier
            .weight(1f)
            .testTag("gemini_key_input"),
    )
}
