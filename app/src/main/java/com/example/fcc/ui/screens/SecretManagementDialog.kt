package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.secrets.SecretMeta

@Composable
internal fun SecretManagementDialog(
    secrets: List<SecretMeta>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<SecretMeta?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Credenciais salvas") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (secrets.isEmpty()) {
                    Text("Nenhuma credencial cadastrada.")
                }
                secrets.forEach { secret ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(secret.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                secret.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                if (secret.secret) "Confidencial" else "Não confidencial",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                if (secret.hosts.isEmpty()) "Sem hosts autorizados"
                                else secret.hosts.joinToString(", "),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = { pendingDelete = secret }) {
                            Text("Excluir")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )

    pendingDelete?.let { secret ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir credencial?") },
            text = { Text("A credencial " + secret.label + " será removida do cofre.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(secret.name)
                        pendingDelete = null
                    },
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }
}
