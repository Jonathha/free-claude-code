package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.LocalFccColors

@Composable
internal fun RuntimeAuthRow(authEnabled: Boolean, onAuthEnabledChange: (Boolean) -> Unit) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Autenticação do Proxy", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Exigir token Bearer/x-api-key no localhost", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Switch(
            checked = authEnabled,
            onCheckedChange = onAuthEnabledChange,
            modifier = Modifier.testTag("runtime_auth_switch"),
        )
    }
}
