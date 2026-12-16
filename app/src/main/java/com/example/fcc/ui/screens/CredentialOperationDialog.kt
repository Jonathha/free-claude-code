package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.fcc.secrets.PendingCredentialOperation

@Composable
internal fun CredentialOperationDialog(
    request: PendingCredentialOperation,
    onDecision: (Boolean) -> Unit,
) {
    val listing = request.method == null
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text(if (listing) "Consultar o Cofre?" else "Usar credencial nesta requisição?") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (listing) {
                    Text("O agente receberá somente os rótulos e os domínios autorizados. Nenhum valor será mostrado.")
                } else {
                    Text("${request.method} ${request.destination}", style = MaterialTheme.typography.labelLarge)
                    Text("Credenciais: " + request.credentialNames.joinToString(", "))
                    request.preview?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { Button(onClick = { onDecision(true) }) { Text("Permitir uma vez") } },
        dismissButton = { TextButton(onClick = { onDecision(false) }) { Text("Não permitir") } },
    )
}
