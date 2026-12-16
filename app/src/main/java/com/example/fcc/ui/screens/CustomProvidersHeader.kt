package com.example.fcc.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.theme.LocalFccColors

@Composable
internal fun CustomProvidersHeader(count: Int) {
    val colors = LocalFccColors.current
    Text(
        text = "Provedores Customizados ($count)",
        style = MaterialTheme.typography.labelLarge,
        color = colors.muted,
    )
}
