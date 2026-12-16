package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.WebAuthState
import com.example.ui.theme.LocalFccColors

@Composable
internal fun DeepSeekWebHeader(
    webAuthState: WebAuthState,
    pageProgress: Int,
    isBusy: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(color = colors.panel, tonalElevation = 2.dp) {
        Column {
            DeepSeekWebHeaderRow(
                webAuthState = webAuthState,
                onBack = onBack,
                onClose = onClose,
            )
            if (pageProgress in 1..99 || isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.info,
                )
            }
        }
    }
}
