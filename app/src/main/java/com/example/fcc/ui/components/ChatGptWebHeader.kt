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
internal fun ChatGptWebHeader(
    webAuthState: WebAuthState,
    pageProgress: Int,
    onBack: () -> Unit,
    onSwitchToDeviceCode: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(color = colors.panel, tonalElevation = 2.dp) {
        Column {
            ChatGptWebHeaderRow(
                webAuthState = webAuthState,
                onBack = onBack,
                onSwitchToDeviceCode = onSwitchToDeviceCode,
                onClose = onClose,
            )
            if (pageProgress in 1..99 || webAuthState is WebAuthState.InProgress) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                )
            }
        }
    }
}
