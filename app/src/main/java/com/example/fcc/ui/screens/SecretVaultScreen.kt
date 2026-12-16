package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.secrets.SecretMeta
import com.example.fcc.ui.FccViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SecretVaultScreen(
    viewModel: FccViewModel,
    modifier: Modifier = Modifier,
    header: @Composable (onAdd: () -> Unit) -> Unit,
) {
    val entries by viewModel.savedSecretMetas.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SecretMeta?>(null) }
    var feedback by remember { mutableStateOf("") }
    val reveal = rememberSecretVaultReveal(viewModel.runtime.secretStore, onError = { feedback = it })

    val openAdd = { feedback = ""; adding = true }
    Column(modifier.fillMaxSize()) {
        header(openAdd)
        if (feedback.isNotEmpty()) {
            Text(feedback, Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall)
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(18.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Nenhuma credencial cadastrada.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = openAdd) { Text("Adicionar credencial") }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.name }) { entry ->
                    SecretVaultRow(entry, onReveal = { feedback = ""; reveal(entry) }, onDelete = { deleting = entry })
                }
            }
        }
    }

    if (adding) {
        SecretVaultAddDialog(onDismiss = { adding = false }, onSave = { name, host, key ->
            withContext(Dispatchers.IO) {
                viewModel.runtime.secretBroker.addLocalCredential(name, host, key).also {
                    if (it == null) viewModel.refreshSavedSecrets()
                }
            }
        }, onSaved = { adding = false; feedback = "Credencial salva." })
    }
    deleting?.let { entry ->
        SecretVaultDeleteDialog(entry, onDismiss = { deleting = null }, onDelete = {
            withContext(Dispatchers.IO) { viewModel.deleteSavedSecret(entry.name) }
        }, onDeleted = { deleting = null; feedback = "Credencial excluída." })
    }
}
