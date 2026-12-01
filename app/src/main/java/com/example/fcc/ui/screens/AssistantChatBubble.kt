package com.example.fcc.ui.screens

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar
import com.example.fcc.ui.components.ChatMarkdownContent
import com.example.fcc.ui.components.ExclusiveGeneratingIndicator
import com.example.fcc.ui.components.PreviewArtifactCard
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun AssistantChatBubble(
    message: ChatUiMessage,
    onConnectAccount: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showThinking by remember(message.id) { mutableStateOf(false) }
    var copiedResponse by remember(message.id) { mutableStateOf(false) }
    var isSpeaking by remember(message.id) { mutableStateOf(false) }
    var ttsReady by remember(message.id) { mutableStateOf(false) }
    val textToSpeech = remember(context, message.id) {
        TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }

    DisposableEffect(textToSpeech) {
        textToSpeech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }

            override fun onDone(utteranceId: String?) {
                isSpeaking = false
            }

            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        onDispose {
            textToSpeech.stop()
            textToSpeech.shutdown()
            isSpeaking = false
        }
    }

    LaunchedEffect(copiedResponse) {
        if (copiedResponse) {
            delay(1800L)
            copiedResponse = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (message.thinking.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.panel,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showThinking = !showThinking },
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (message.isStreaming && message.text.isBlank() && message.agentSteps.isEmpty()) {
                                ExclusiveGeneratingIndicator()
                            }
                            Text(
                                text = if (message.isStreaming && message.text.isBlank()) "Pensando..." else "Ver raciocínio",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Icon(
                            imageVector = if (showThinking) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AnimatedVisibility(visible = showThinking) {
                        SelectionContainer {
                            Text(
                                text = message.thinking,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (message.isError) {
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
        } else {
            val waitingFirstToken = message.isStreaming &&
                message.text.isEmpty() &&
                message.thinking.isEmpty() &&
                message.agentSteps.isEmpty() &&
                message.previewArtifacts.isEmpty()

            AnimatedVisibility(
                visible = waitingFirstToken,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExclusiveGeneratingIndicator()
                }
            }

            if (message.text.isNotEmpty()) {
                ChatMarkdownContent(text = message.text)
            }

            // Discreet inline background activity bar ("••• Publicando um artefato >")
            val hasActivityToShow = message.agentSteps.isNotEmpty() ||
                (message.isStreaming &&
                    message.activePhase != AgentPhase.IDLE &&
                    message.activePhase != AgentPhase.STREAMING_FINAL &&
                    !waitingFirstToken)
            if (hasActivityToShow) {
                AgentBackgroundStatusBar(
                    steps = message.agentSteps,
                    activePhase = message.activePhase,
                    activePhaseLabel = message.activePhaseLabel,
                    isStreaming = message.isStreaming,
                    onClick = onOpenSummary,
                )
            }

            // Interactive HTML / site preview cards generated by agent
            if (message.previewArtifacts.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    message.previewArtifacts.forEach { artifact ->
                        PreviewArtifactCard(
                            artifact = artifact,
                            onOpenPreview = { onOpenPreview(artifact) },
                        )
                    }
                }
            }

            if (!message.isStreaming && message.text.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(message.text))
                            copiedResponse = true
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
                    IconButton(
                        onClick = {
                            if (isSpeaking || textToSpeech.isSpeaking) {
                                textToSpeech.stop()
                                isSpeaking = false
                            } else if (ttsReady) {
                                textToSpeech.language = Locale("pt", "BR")
                                val spokenText = prepareAssistantSpeechText(message.text)
                                if (spokenText.isNotBlank()) {
                                    textToSpeech.speak(
                                        spokenText,
                                        TextToSpeech.QUEUE_FLUSH,
                                        null,
                                        "assistant-${message.id}",
                                    )
                                }
                            }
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
                }
            }
        }
    }
}
internal fun prepareAssistantSpeechText(markdown: String): String {
    return markdown
        .replace(Regex("```[\\w-]*(?::[^\\n]*)?\\n[\\s\\S]*?```"), "bloco de código")
        .replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("`([^`]+)`"), "$1")
        .replace(Regex("(?m)^\\s*#{1,6}\\s*"), "")
        .replace(Regex("(?m)^\\s*[-*+]\\s+"), "")
        .replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
        .replace(Regex("[*_~]{1,3}"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
