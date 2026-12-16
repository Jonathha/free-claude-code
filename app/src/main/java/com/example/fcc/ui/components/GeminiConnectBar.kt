package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.WebAuthState
import com.example.ui.theme.LocalFccColors

@Composable
internal fun GeminiConnectBar(
    webAuthState: WebAuthState,
    apiKeyInput: String,
    isBusy: Boolean,
    onKeyChange: (String) -> Unit,
    clipboard: ClipboardManager,
    onConnectKey: (String) -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(
        color = colors.panel,
        border = BorderStroke(1.dp, colors.lineStrong),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (webAuthState is WebAuthState.Failed) {
                Text(
                    text = webAuthState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                )
            }
            GeminiKeyRow(
                apiKeyInput = apiKeyInput,
                isBusy = isBusy,
                onKeyChange = onKeyChange,
                clipboard = clipboard,
                onConnectKey = onConnectKey,
            )
        }
    }
}
