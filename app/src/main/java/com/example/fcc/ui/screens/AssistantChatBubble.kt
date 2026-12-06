package com.example.fcc.ui.screens

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar
import kotlinx.coroutines.delay
import java.util.Locale

@Stable
internal class ChatSpeechController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingMessageId: String? = null
    private var pendingText: String? = null

    var speakingMessageId by mutableStateOf<String?>(null)
        private set

    fun toggle(messageId: String, markdownText: String) {
        if (speakingMessageId == messageId) {
            pendingMessageId = null
            pendingText = null
            tts?.stop()
            speakingMessageId = null
            return
        }
        val spokenText = prepareAssistantSpeechText(markdownText)
        if (spokenText.isBlank()) return

        if (tts == null) {
            pendingMessageId = messageId
            pendingText = spokenText
            speakingMessageId = messageId
            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    ttsReady = status == TextToSpeech.SUCCESS
                    val engine = tts
                    if (ttsReady && engine != null) {
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                val id = utteranceId?.removePrefix("assistant-")
                                mainHandler.post { speakingMessageId = id }
                            }

                            override fun onDone(utteranceId: String?) {
                                val id = utteranceId?.removePrefix("assistant-")
                                mainHandler.post {
                                    if (speakingMessageId == id) speakingMessageId = null
                                }
                            }

                            @Suppress("DEPRECATION")
                            override fun onError(utteranceId: String?) {
                                val id = utteranceId?.removePrefix("assistant-")
                                mainHandler.post {
                                    if (speakingMessageId == id) speakingMessageId = null
                                }
                            }
                        })
                        val targetId = pendingMessageId
                        val targetText = pendingText
                        pendingMessageId = null
                        pendingText = null
                        if (targetId != null && targetText != null) {
                            speakInternal(engine, targetId, targetText)
                        }
                    } else {
                        pendingMessageId = null
                        pendingText = null
                        speakingMessageId = null
                    }
                }
            }
            return
        }

        val engine = tts ?: return
        if (!ttsReady) {
            pendingMessageId = messageId
            pendingText = spokenText
            speakingMessageId = messageId
            return
        }
        speakInternal(engine, messageId, spokenText)
    }

    private fun speakInternal(engine: TextToSpeech, messageId: String, spokenText: String) {
        engine.language = Locale("pt", "BR")
        speakingMessageId = messageId
        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "assistant-$messageId")
    }

    fun release() {
        pendingMessageId = null
        pendingText = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        speakingMessageId = null
    }
}

@Composable
internal fun AssistantChatBubble(
    message: ChatUiMessage,
    isSpeaking: Boolean,
    onToggleSpeech: () -> Unit,
    onConnectAccount: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
    onSelectText: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    var copiedResponse by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copiedResponse) {
        if (copiedResponse) {
            delay(1800L)
            copiedResponse = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!message.isStreaming && message.agentSteps.isEmpty()) {
            AssistantThinkingSection(message = message, onOpenSummary = onOpenSummary)
        }
        if (message.isError) {
            if (message.streamErrorDetail != null) {
                AssistantTimelineSection(message = message, onOpenSummary = onOpenSummary)
                AssistantPreviewSection(message = message, onOpenPreview = onOpenPreview)
            }
            AssistantErrorSection(message = message, onConnectAccount = onConnectAccount)
        } else {
            val waitingFirstToken = message.isStreaming &&
                message.text.isEmpty() &&
                message.agentSteps.isEmpty() &&
                message.previewArtifacts.isEmpty()
            if (waitingFirstToken) {
                AgentBackgroundStatusBar(
                    steps = emptyList(), activePhase = message.activePhase,
                    activePhaseLabel = message.activePhaseLabel.ifBlank { "Recebendo solicitação" },
                    isStreaming = true, onClick = onOpenSummary,
                )
            }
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
                    onToggleSpeech = onToggleSpeech,
                    onSelectText = onSelectText,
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


