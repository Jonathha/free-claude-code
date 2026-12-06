package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.fcc.secrets.PendingSecretRequest
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SecretRequestDialog(
    request: PendingSecretRequest,
    onDismiss: () -> Unit,
    onSubmit: (String, Map<String, String>) -> Boolean,
    onCancel: (String) -> Unit,
) {
    val values = remember(request.id) {
        mutableStateMapOf<String, String>().apply {
            request.spec.fields.forEach { put(it.name, "") }
        }
    }
    val scope = rememberCoroutineScope()
    val colors = LocalFccColors.current
    var submitting by remember(request.id) { mutableStateOf(false) }
    var submissionError by remember(request.id) { mutableStateOf(false) }
    val requiredFieldsReady = values.values.any { it.isNotEmpty() } &&
        request.spec.fields.all { field ->
            field.optional || !values[field.name].isNullOrEmpty()
        }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !submitting,
            dismissOnClickOutside = !submitting,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
        shape = RoundedCornerShape(24.dp),
        containerColor = colors.panel,
        title = { Text(request.spec.title, color = colors.textStrong) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (request.spec.message.isNotBlank()) {
                    Text(request.spec.message, color = colors.muted)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.panelStrong,
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (request.spec.hosts.isEmpty()) "Somente no cofre" else "Domínios autorizados",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textStrong,
                        )
                        if (request.spec.hosts.isNotEmpty()) {
                            Text(
                                request.spec.hosts.joinToString("\n"),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }
                if (request.spec.replace) {
                    Text(
                        text = "Ao salvar, um valor existente com o mesmo nome pode ser substituído.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
                request.spec.fields.forEach { field ->
                    OutlinedTextField(
                        value = values[field.name].orEmpty(),
                        enabled = !submitting,
                        keyboardOptions = if (field.secret) KeyboardOptions(keyboardType = KeyboardType.Password)
                        else KeyboardOptions.Default,
                        onValueChange = { value ->
                            if (value.length <= field.maxLength) {
                                values[field.name] = value
                                submissionError = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(field.label) },
                        placeholder = {
                            if (field.placeholder.isNotBlank()) Text(field.placeholder)
                        },
                        supportingText = {
                            val details = listOfNotNull(
                                field.hint.takeIf { it.isNotBlank() },
                                field.prefix.takeIf { it.isNotBlank() }?.let { "Prefixo aplicado: $it" },
                            ).joinToString(" • ")
                            if (details.isNotBlank()) Text(details)
                        },
                        singleLine = !field.multiline,
                        minLines = if (field.multiline) 3 else 1,
                        maxLines = if (field.multiline) 5 else 1,
                        visualTransformation = if (field.secret) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                    )
                }
                if (submissionError) {
                    Text(
                        text = if (request.spec.replace) {
                            "Confira os valores informados e tente novamente."
                        } else {
                            "Confira os valores informados. Credenciais existentes não serão substituídas."
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val payload = values.toMap()
                    submitting = true
                    scope.launch {
                        val accepted = withContext(Dispatchers.IO) { onSubmit(request.id, payload) }
                        if (accepted) {
                            values.clear()
                            onDismiss()
                        } else {
                            submitting = false
                            submissionError = true
                        }
                    }
                },
                enabled = requiredFieldsReady && !submitting,
            ) {
                Text(if (submitting) "Salvando…" else request.spec.submitLabel)
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = { onCancel(request.id) }) {
                Text("Cancelar")
            }
        },
    )
}
