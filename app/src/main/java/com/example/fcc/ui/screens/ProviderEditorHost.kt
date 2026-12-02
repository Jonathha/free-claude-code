package com.example.fcc.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProviderEditorHost(
    provider: ProviderDescriptor,
    config: FccConfig,
    checkResult: ProviderCheckResult?,
    isTesting: Boolean,
    onTest: () -> Unit,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.panel,
    ) {
        ProviderEditorSheet(
            provider = provider,
            config = config,
            checkResult = checkResult,
            isTesting = isTesting,
            onTest = onTest,
            onSave = { keys, baseUrl, proxyUrl, extraKey, extraVal ->
                onSave(keys, baseUrl, proxyUrl, extraKey, extraVal)
                onDismiss()
            },
            onClose = onDismiss,
        )
    }
}
