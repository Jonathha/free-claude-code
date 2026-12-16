package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ResponseSourcesButton
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AssistantResponseActions(
    message: ChatUiMessage,
    copiedResponse: Boolean,
    isSpeaking: Boolean,
    onCopy: () -> Unit,
    onToggleSpeech: () -> Unit,
    onSelectText: (() -> Unit)? = null,
    onOpenSources: () -> Unit = {},
) {
    val colors = LocalFccColors.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(
            onClick = {
                onCopy()
            },
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                imageVector = if (copiedResponse) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = "Copiar resposta",
                tint = if (copiedResponse) colors.accent else colors.muted,
                modifier = Modifier.size(16.dp),
            )
        }
        if (onSelectText != null) {
            IconButton(
                onClick = onSelectText,
                modifier = Modifier.size(34.dp).testTag("assistant_select_text_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.fcc_chat_select_text),
                    contentDescription = "Selecionar texto",
                    tint = colors.muted,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        IconButton(
            onClick = {
                onToggleSpeech()
            },
            modifier = Modifier.size(34.dp).testTag("assistant_speak_button"),
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                contentDescription = if (isSpeaking) "Parar leitura" else "Ouvir resposta",
                tint = if (isSpeaking) colors.accent else colors.muted,
                modifier = Modifier.size(17.dp),
            )
        }
        if (!message.isStreaming && !message.isError && message.text.isNotBlank() &&
            message.activePhase != com.example.fcc.agent.AgentPhase.CANCELLED) {
            ResponseSourcesButton(message.researchSources, onOpenSources)
        }
    }
}
