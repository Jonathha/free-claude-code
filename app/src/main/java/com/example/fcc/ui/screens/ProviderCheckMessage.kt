package com.example.fcc.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.fcc.proxy.ProviderCheckResult
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderCheckMessage(checkResult: ProviderCheckResult) {
    val colors = LocalFccColors.current
    Text(
        text = checkResult.message,
        style = MaterialTheme.typography.bodySmall,
        color = if (checkResult.ok) colors.accent else colors.error,
    )
}
