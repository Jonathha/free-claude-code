package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatUiMessage
import com.example.ui.theme.LocalFccColors

private fun isProviderChallenge(error: String): Boolean =
    error.contains("CHALLENGE_REQUIRED", ignoreCase = true)

internal fun isWebAccountConnectionError(error: String): Boolean {
    val message = error.trim().lowercase()
    return isProviderChallenge(error) || message == "missing credential for openai. configure an api key in providers." ||
        message == "missing credential for deepseek_web. configure an api key in providers." ||
        message.startsWith("sessão chatgpt exige autenticação") ||
        message.startsWith("sessão deepseek web exige autenticação") ||
        message.startsWith("conta deepseek web não conectada") ||
        message.startsWith("conta deepseek web desconectada") ||
        message.startsWith("sessão deepseek web expirada") ||
        message.startsWith("o deepseek solicitou novo login")
}

@Composable
internal fun AssistantErrorSection(
    message: ChatUiMessage,
    onConnectAccount: () -> Unit,
) {
    val colors = LocalFccColors.current
    val error = message.streamErrorDetail ?: message.text

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.errorBg,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (isProviderChallenge(error)) "O provedor exige uma verificação. Abra a conta correspondente e conclua a verificação oficial antes de continuar." else error,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.error,
            )
            if (isWebAccountConnectionError(error)) {
                OutlinedButton(
                    onClick = onConnectAccount,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(if (isProviderChallenge(error)) "Abrir conta" else "Conectar ChatGPT ou DeepSeek")
                }
            }
        }
    }
}
