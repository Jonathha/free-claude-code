package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelPickerActions(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = LocalFccColors.current
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
        OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
        Button(
            onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_model_picker_button"),
        ) { Text("Trocar Modelo") }
    }
}
