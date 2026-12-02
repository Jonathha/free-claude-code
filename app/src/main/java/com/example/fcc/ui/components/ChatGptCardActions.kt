package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptCardActions(
    chatGptConnected: Boolean,
    onChooseChatGpt: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onChooseChatGpt,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("connect_chatgpt_button"),
        ) {
            Text(if (chatGptConnected) "Reconectar ChatGPT" else "Entrar no ChatGPT")
        }
        if (chatGptConnected) {
            OutlinedButton(
                onClick = onDisconnectChatGpt,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Sair")
            }
        }
    }
}
