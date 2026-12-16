package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun GeminiKeyRow(
    apiKeyInput: String,
    isBusy: Boolean,
    onKeyChange: (String) -> Unit,
    clipboard: ClipboardManager,
    onConnectKey: (String) -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GeminiKeyInputField(apiKeyInput = apiKeyInput, onKeyChange = onKeyChange)
        GeminiConnectButton(
            apiKeyInput = apiKeyInput,
            isBusy = isBusy,
            clipboard = clipboard,
            onKeyChange = onKeyChange,
            onConnectKey = onConnectKey,
            accent = colors.info,
            textColor = colors.textStrong,
        )
    }
}
