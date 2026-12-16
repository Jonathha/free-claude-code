package com.example.fcc.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import com.example.fcc.model.CustomProviderDef
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomProviderHost(onSave: (CustomProviderDef) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalFccColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.panel,
    ) {
        CustomProviderSheet(
            onSave = { def ->
                onSave(def)
                onDismiss()
            },
            onClose = onDismiss,
        )
    }
}
