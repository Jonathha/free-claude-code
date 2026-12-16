package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatEmptyAccountCard(
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenAdvancedProviders: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Conecte sua conta para começar",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textStrong,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Escolha ChatGPT ou DeepSeek no nosso proxy web.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            ChatEmptyAccountButtons(onOpenConnect = onOpenConnect)
            TextButton(onClick = onOpenAdvancedProviders) {
                Text("Outros provedores (Groq, NVIDIA NIM, OpenRouter)")
            }
        }
    }
}
