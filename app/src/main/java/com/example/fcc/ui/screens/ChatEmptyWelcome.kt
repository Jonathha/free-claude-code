package com.example.fcc.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatEmptyWelcome(title: String = "Como posso ajudar?") {
    val colors = LocalFccColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textStrong,
        textAlign = TextAlign.Center,
    )
}
