package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun GeminiConnectButton(
    apiKeyInput: String,
    isBusy: Boolean,
    clipboard: ClipboardManager,
    onKeyChange: (String) -> Unit,
    onConnectKey: (String) -> Unit,
    accent: Color,
    textColor: Color,
) {
    Button(
        onClick = {
            val candidate = apiKeyInput.trim().ifBlank {
                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                if (pasted.isNotBlank()) onKeyChange(pasted)
                pasted
            }
            onConnectKey(candidate)
        },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(containerColor = accent),
        modifier = Modifier
            .heightIn(min = 52.dp)
            .testTag("gemini_connect_submit"),
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = textColor,
            )
        } else {
            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (apiKeyInput.isBlank()) "Colar e Conectar" else "Conectar")
        }
    }
}
