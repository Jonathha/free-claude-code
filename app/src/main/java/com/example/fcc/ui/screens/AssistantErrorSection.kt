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

@Composable
internal fun AssistantErrorSection(
    message: ChatUiMessage,
    onConnectAccount: () -> Unit,
) {
    val colors = LocalFccColors.current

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
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                    )
                    OutlinedButton(
                        onClick = onConnectAccount,
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) {
                        Text("Conectar ChatGPT ou Gemini")
                    }
                }
            }
}
