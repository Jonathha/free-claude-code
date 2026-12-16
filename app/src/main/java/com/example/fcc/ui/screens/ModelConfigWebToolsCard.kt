package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.FccSectionCard
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelConfigWebToolsCard(draft: ModelConfigDraft) {
    val colors = LocalFccColors.current
    FccSectionCard(
        title = "Ferramentas Web",
        subtitle = "Políticas de busca e leitura web do servidor",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Ativar Ferramentas Web", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("ENABLE_WEB_SERVER_TOOLS", style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Switch(checked = draft.enableWebTools, onCheckedChange = { draft.enableWebTools = it })
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Permitir Redes Privadas", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("WEB_FETCH_ALLOW_PRIVATE_NETWORKS", style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Switch(checked = draft.allowPrivateNet, onCheckedChange = { draft.allowPrivateNet = it })
        }
    }
}
