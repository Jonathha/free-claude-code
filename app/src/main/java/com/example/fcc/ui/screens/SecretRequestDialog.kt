package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.fcc.secrets.PendingSecretRequest

@Composable
internal fun SecretRequestDialog(
    request: PendingSecretRequest,
    onDismiss: () -> Unit,
    onSubmit: (String, Map<String, String>) -> Unit,
    onCancel: (String) -> Unit,
) {
    val values = remember(request.id) {
        mutableStateMapOf<String, String>().apply {
            request.spec.fields.forEach { put(it.name, "") }
        }
    }
    val requiredFieldsReady = request.spec.fields.all { field ->
        field.optional || !values[field.name].isNullOrEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                request.spec.fields.forEach { field ->
                    OutlinedTextField(
                        value = values[field.name].orEmpty(),
                        onValueChange = { value ->
                            if (value.length <= field.maxLength) values[field.name] = value
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(field.label) },
                        placeholder = field.placeholder.takeIf { it.isNotBlank() }?.let { hint ->
                            { Text(hint) }
                        },
                        supportingText = field.hint.takeIf { it.isNotBlank() }?.let { hint ->
                            { Text(hint) }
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(request.id, values.toMap()) },
                enabled = requiredFieldsReady,
            ) {
                Text(request.spec.submitLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = { onCancel(request.id) }) {
                Text("Cancelar")
            }
        },
    )
}
