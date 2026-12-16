package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.WebAuthState
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptWebHeaderRow(
    webAuthState: WebAuthState,
    onBack: () -> Unit,
    onSwitchToDeviceCode: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Conectar ChatGPT",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textStrong,
            )
            Text(
                text = when (webAuthState) {
                    is WebAuthState.InProgress -> webAuthState.message
                    is WebAuthState.Failed -> webAuthState.message
                    else -> "Proxy Web OAuth seguro (localhost)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (webAuthState is WebAuthState.Failed) colors.error else colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onSwitchToDeviceCode) {
            Text("Usar código")
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Fechar")
        }
    }
}
