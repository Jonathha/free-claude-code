package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
    var submitting by remember(request.id) { mutableStateOf(false) }
    var submissionError by remember(request.id) { mutableStateOf(false) }
    val requiredFieldsReady = request.spec.fields.all { field ->
        field.optional || !values[field.name].isNullOrEmpty()
    }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text(request.spec.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (request.spec.message.isNotBlank()) {
                    Text(request.spec.message)
                }
                Text(
                    text = if (request.spec.hosts.isEmpty()) {
                        "Nenhum host foi autorizado para usar estas credenciais."
                    } else {
                        "Uso autorizado somente em: " + request.spec.hosts.joinToString(", ")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                        text = "Confira os valores informados e tente novamente.",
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
                        submitting = false
                        submissionError = !accepted
                        if (accepted) {
                            values.clear()
                            onDismiss()
                        }
                    }
                },
                enabled = requiredFieldsReady && !submitting,
            ) {
                Text(request.spec.submitLabel)
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = { onCancel(request.id) }) {
                Text("Cancelar")
            }
        },
    )
}
