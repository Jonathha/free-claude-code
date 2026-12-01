package com.example.fcc.ui.screens

import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar
import com.example.fcc.ui.components.AgentSummaryBottomSheet
import com.example.fcc.ui.components.ChatMarkdownContent
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.ui.components.ExclusiveGeneratingIndicator
import com.example.fcc.ui.components.FluidChatComposer
import com.example.fcc.ui.components.LocalImageThumbnail
import com.example.fcc.ui.components.PreviewArtifactCard
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

private val STARTER_PROMPTS = listOf(
    "Crie um site aleatório interativo",
    "Escreva uma função em Kotlin com corrotinas",
    "Verifique os arquivos do meu workspace",
    "Explique computação quântica de forma simples",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    config: FccConfig,
    messages: List<ChatUiMessage>,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    onAttachImageUri: (Uri?) -> Unit,
    onRemovePendingImage: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit = {},
    externalVoiceText: String? = null,
    isVoiceListening: Boolean = false,
    voiceLevel: Float = 0f,
    onToggleVoice: (String) -> Unit = {},
    onManualDraftEditDuringVoice: (String) -> Unit = {},
) {
    val colors = LocalFccColors.current
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    var shouldAutoScroll by remember { mutableStateOf(true) }
    var summaryTargetMessageId by remember { mutableStateOf<String?>(null) }

    // Sync real-time voice transcription updates smoothly into the composer draft
    LaunchedEffect(externalVoiceText) {
        if (externalVoiceText != null && externalVoiceText != draft) {
            draft = externalVoiceText
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAttachImageUri(uri)
        }
    }

    val hasAnyAccount = remember(config) {
        config.openaiAccessToken.isNotBlank() ||
            ProviderCatalog.ALL.any { it.isConfigured(config) && !it.isLocal } ||
            config.customProviders.any { it.apiKeys.isNotEmpty() }
    }

    // Track manual user scrolling: if user scrolls up away from bottom, stop forcing scroll
    LaunchedEffect(listState) {
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                listState.canScrollForward,
                listState.firstVisibleItemIndex,
            )
        }
            .distinctUntilChanged()
            .collect { (scrolling, canScrollForward, _) ->
                if (scrolling && canScrollForward) {
                    shouldAutoScroll = false
                } else if (!canScrollForward) {
                    shouldAutoScroll = true
                }
            }
    }

    // Scroll smoothly when a new message is added
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && shouldAutoScroll) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // Keep following streamed tokens, steps, and preview cards smoothly while auto-scroll is active
    val lastMsg = messages.lastOrNull()
    LaunchedEffect(
        lastMsg?.text?.length ?: 0,
        lastMsg?.thinking?.length ?: 0,
        lastMsg?.agentSteps?.size ?: 0,
        lastMsg?.previewArtifacts?.size ?: 0,
        isStreaming,
    ) {
        if (messages.isNotEmpty() && isStreaming && shouldAutoScroll) {
            listState.scrollToItem(messages.lastIndex, Int.MAX_VALUE / 2)
        }
    }

    val submitCurrentMessage = {
        val currentDraft = draft
        if ((currentDraft.isNotBlank() || pendingAttachment != null) && !isStreaming && !isPreparingImage) {
            draft = ""
            shouldAutoScroll = true
            onSendMessage(currentDraft)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .navigationBarsPadding()
            .imePadding()
            .testTag("chat_screen"),
    ) {
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(colors.panelStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Text(
                        text = "Como posso ajudar?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textStrong,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = CircleShape,
                        color = colors.panel,
                        border = BorderStroke(1.dp, colors.lineStrong),
                        modifier = Modifier
                            .clickable(onClick = onOpenModelPicker)
                            .testTag("chat_empty_model_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = formatModelFriendly(config.model),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Trocar modelo",
                                tint = colors.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (!hasAnyAccount) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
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
                                    text = "Escolha ChatGPT ou Gemini no nosso proxy web.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onOpenConnect(ConnectInitialTarget.CHATGPT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("empty_connect_chatgpt"),
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ChatGPT", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onOpenConnect(ConnectInitialTarget.GEMINI) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("empty_connect_gemini"),
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gemini", maxLines = 1)
                                    }
                                }
                                TextButton(onClick = onOpenAdvancedProviders) {
                                    Text("Outros provedores (Groq, NVIDIA NIM, OpenRouter)")
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            STARTER_PROMPTS.forEach { suggestion ->
                                Surface(
                                    onClick = {
                                        shouldAutoScroll = true
                                        onSendMessage(suggestion)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.panel,
                                    border = BorderStroke(1.dp, colors.lineStrong),
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textStrong,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(
                    items = messages,
                    key = { it.id },
                    contentType = { it.role },
                ) { msg ->
                    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        if (msg.role == "user") {
                            UserChatBubble(message = msg)
                        } else {
                            AssistantChatBubble(
                                message = msg,
                                onConnectAccount = { onOpenConnect(ConnectInitialTarget.CHOOSE) },
                                onOpenSummary = { summaryTargetMessageId = msg.id },
                                onOpenPreview = onOpenPreview,
                            )
                        }
                    }
                }
            }
        }

        FluidChatComposer(
            draft = draft,
            onDraftChange = { newText ->
                if (isVoiceListening && newText != externalVoiceText) {
                    onManualDraftEditDuringVoice(newText)
                }
                draft = newText
            },
            pendingAttachment = pendingAttachment,
            isPreparingImage = isPreparingImage,
            isStreaming = isStreaming,
            isVoiceListening = isVoiceListening,
            voiceLevel = voiceLevel,
            onToggleVoice = { onToggleVoice(draft) },
            onPickImage = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemoveImage = onRemovePendingImage,
            onSend = submitCurrentMessage,
            onStop = onStopStreaming,
        )
    }

    val summaryMessage = remember(messages, summaryTargetMessageId) {
        messages.firstOrNull { it.id == summaryTargetMessageId }
    }
    if (summaryMessage != null) {
        AgentSummaryBottomSheet(
            steps = summaryMessage.agentSteps,
            activePhase = summaryMessage.activePhase,
            activePhaseLabel = summaryMessage.activePhaseLabel,
            isStreaming = summaryMessage.isStreaming,
            onDismiss = { summaryTargetMessageId = null },
        )
    }
}
