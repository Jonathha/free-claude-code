package com.example.fcc.ui.screens

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun AssistantChatBubble(
    message: ChatUiMessage,
    onConnectAccount: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
) {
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
        AssistantThinkingSection(
            message = message,
            showThinking = showThinking,
            onToggleThinking = { showThinking = !showThinking },
        )
        if (message.isError) {
            AssistantErrorSection(message = message, onConnectAccount = onConnectAccount)
        } else {
            val waitingFirstToken = message.isStreaming &&
                message.text.isEmpty() &&
                message.thinking.isEmpty() &&
                message.agentSteps.isEmpty() &&
                message.previewArtifacts.isEmpty()
            AssistantWaitingIndicator(waitingFirstToken = waitingFirstToken)
            AssistantTimelineSection(message = message, onOpenSummary = onOpenSummary)
            AssistantPreviewSection(message = message, onOpenPreview = onOpenPreview)
            if (!message.isStreaming && message.text.isNotBlank()) {
                AssistantResponseActions(
                    message = message,
                    copiedResponse = copiedResponse,
                    isSpeaking = isSpeaking,
                    onCopy = {
                        clipboard.setText(AnnotatedString(message.text))
                        copiedResponse = true
                    },
                    onToggleSpeech = {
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
                )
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


