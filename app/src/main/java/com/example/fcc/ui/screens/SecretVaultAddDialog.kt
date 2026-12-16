package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.fcc.secrets.SECRET_MAX_VALUE_LENGTH
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SecretVaultAddDialog(
    onDismiss: () -> Unit,
    onSave: suspend (String, String, String) -> String?,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val colors = LocalFccColors.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val savingState = rememberUpdatedState(saving)
    val canMove = remember { { target: SheetValue -> target != SheetValue.Hidden || !savingState.value } }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = ModalBottomSheetProperties(
            securePolicy = SecureFlagPolicy.SecureOn, shouldDismissOnBackPress = !saving,
        ),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = canMove),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = colors.panel,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxHeight).imePadding()
                .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Adicionar credencial", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { if (it.length <= 64) { name = it; error = null } },
                Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Nome") }, singleLine = true,
                placeholder = { Text("Ex.: GITHUB_TOKEN") })
            OutlinedTextField(host, { if (it.length <= 253) { host = it; error = null } }, Modifier.fillMaxWidth(),
                enabled = !saving, label = { Text("Domínio autorizado (opcional)") }, singleLine = true,
                supportingText = { Text("Em branco, a chave fica apenas no cofre. Para autorizar, use o domínio exato.") })
            OutlinedTextField(key, { if (it.length <= SECRET_MAX_VALUE_LENGTH) { key = it; error = null } },
                Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Chave") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving && name.isNotBlank() && key.isNotBlank(),
                onClick = {
                    saving = true
                    scope.launch {
                        error = onSave(name, host, key)
                        saving = false
                        if (error == null) {
                            key = ""
                            onSaved()
                        }
                    }
                },
            ) { Text(if (host.isBlank()) "Salvar" else "Salvar e autorizar") }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), enabled = !saving) { Text("Cancelar") }
        }
    }
}
