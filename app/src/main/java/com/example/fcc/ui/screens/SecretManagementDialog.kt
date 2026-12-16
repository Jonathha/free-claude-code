package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.secrets.SecretMeta
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

@Composable
internal fun SecretVaultRow(entry: SecretMeta, onReveal: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalFccColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.panel,
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(entry.label, style = MaterialTheme.typography.titleSmall)
            if (entry.name != entry.label) Text(entry.name, color = colors.muted, style = MaterialTheme.typography.labelSmall)
            Text(
                text = if (entry.hosts.isEmpty()) "Sem domínio autorizado" else entry.hosts.joinToString(", "),
                color = colors.muted,
                style = MaterialTheme.typography.bodySmall,
            )
            Text("••••••••", style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = onReveal, modifier = Modifier.weight(1f)) { Text("Revelar chave") }
                TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("Excluir", color = colors.error) }
            }
        }
    }
}

@Composable
internal fun SecretVaultDeleteDialog(
    entry: SecretMeta,
    onDismiss: () -> Unit,
    onDelete: suspend () -> Boolean,
    onDeleted: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val colors = LocalFccColors.current
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = colors.panelStrong,
        title = { Text("Excluir ${entry.label}?") },
        text = {
            Text(if (failed) "A chave não foi removida. Tente novamente."
                else "A chave será removida deste aparelho. A IA não poderá mais usá-la.")
        },
        confirmButton = {
            Button(
                enabled = !deleting,
                colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.bg),
                onClick = {
                    deleting = true
                    scope.launch {
                        val removed = onDelete()
                        deleting = false
                        if (removed) onDeleted() else failed = true
                    }
                },
            ) { Text("Excluir chave") }
        },
        dismissButton = { TextButton(enabled = !deleting, onClick = onDismiss) { Text("Cancelar") } },
    )
}
