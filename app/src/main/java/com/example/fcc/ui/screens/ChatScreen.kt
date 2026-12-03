package com.example.fcc.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.fcc.secrets.PendingSecretRequest
import com.example.fcc.secrets.SecretMeta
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
import java.util.Locale

internal val STARTER_PROMPTS = listOf(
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
    pendingSecretRequest: PendingSecretRequest? = null,
    onSubmitSecretRequest: (String, Map<String, String>) -> Boolean = { _, _ -> false },
    onCancelSecretRequest: (String) -> Unit = {},
    savedSecrets: List<SecretMeta> = emptyList(),
    onDeleteSavedSecret: (String) -> Unit = {},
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
    val context = LocalContext.current
    val speechController = remember(context) { ChatSpeechController(context) }
    DisposableEffect(speechController) {
        onDispose { speechController.release() }
    }
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    var shouldAutoScroll by remember { mutableStateOf(true) }
    var lastMessageHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var autoScrollAnimating by remember { mutableStateOf(false) }
    var lastMessageCount by remember { mutableIntStateOf(messages.size) }
    var summaryTargetMessageId by remember { mutableStateOf<String?>(null) }
    var showSecretRequestDialog by remember { mutableStateOf(false) }
    var showSecretManagementDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSecretRequest?.id) {
        showSecretRequestDialog = false
    }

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

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .collect { (scrolling, canScrollForward) ->
                // Our own smooth scroll to a new message is not the user scrolling away.
                if (autoScrollAnimating) return@collect
                if (scrolling && canScrollForward) shouldAutoScroll = false
                if (!scrolling && !canScrollForward) shouldAutoScroll = true
            }
    }

    // Follow the streaming answer as it grows: instant, since it runs on every height change.
    // Stays out of the way of the glide to a new turn and does nothing when already at the end,
    // so tokens don't reposition the list (flicker) or interrupt the animation.
    LaunchedEffect(lastMessageHeightPx, bottomOverlayHeightPx, shouldAutoScroll, autoScrollAnimating) {
        if (messages.isNotEmpty() && shouldAutoScroll && !autoScrollAnimating &&
            !listState.isScrollInProgress && listState.canScrollForward
        ) {
            listState.requestScrollToItem(messages.size)
        }
    }

    // Called during composition of each streamed update (before that frame's layout), so the list
    // is pinned to the end in the same frame the text grows. Doing it from onSizeChanged lands one
    // frame late: the new line is drawn below the fold first and then jumps up (flicker per token).
    val currentMessageCount by rememberUpdatedState(messages.size)
    val followStreamingContent: () -> Unit = remember(listState) {
        {
            if (currentMessageCount > 0 && shouldAutoScroll && !autoScrollAnimating &&
                !listState.isScrollInProgress
            ) {
                listState.requestScrollToItem(currentMessageCount)
            }
        }
    }

    // A new turn (sent message / answer placeholder) glides into view; opening or switching a
    // conversation still jumps straight to the end.
    LaunchedEffect(messages.size) {
        val previous = lastMessageCount
        lastMessageCount = messages.size
        if (messages.isEmpty() || !shouldAutoScroll) return@LaunchedEffect
        val isNewTurn = previous > 0 && messages.size - previous in 1..2
        if (isNewTurn) {
            autoScrollAnimating = true
            try {
                listState.animateScrollToItem(messages.size)
            } finally {
                autoScrollAnimating = false
            }
        } else if (!listState.isScrollInProgress) {
            listState.requestScrollToItem(messages.size)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .navigationBarsPadding()
            .imePadding()
            .testTag("chat_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (messages.isEmpty()) {
                ChatScreenEmptyState(
                    config = config,
                    hasAnyAccount = hasAnyAccount,
                    onOpenModelPicker = onOpenModelPicker,
                    onOpenConnect = onOpenConnect,
                    onOpenAdvancedProviders = onOpenAdvancedProviders,
                    onStarterPromptClick = { suggestion ->
                        shouldAutoScroll = true
                        onSendMessage(suggestion)
                    },
                )
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { _, constraints ->
                            layout(constraints.maxWidth, bottomOverlayHeightPx.coerceAtLeast(0)) {}
                        },
                )
            } else {
                ChatScreenMessageList(
                    messages = messages,
                    listState = listState,
                    speechController = speechController,
                    onOpenConnect = onOpenConnect,
                    onOpenSummary = { summaryTargetMessageId = it },
                    onOpenPreview = onOpenPreview,
                    bottomOverlayHeightPx = { bottomOverlayHeightPx },
                    onLastMessageHeightChanged = { lastMessageHeightPx = it },
                    onStreamingContentChanged = followStreamingContent,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { bottomOverlayHeightPx = it.height },
        ) {
        if (pendingSecretRequest != null) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pendingSecretRequest.spec.message.ifBlank { pendingSecretRequest.spec.title },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                OutlinedButton(
                    onClick = { showSecretRequestDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Adicionar credencial")
                }
            }
        }

        if (savedSecrets.isNotEmpty()) {
            TextButton(
                onClick = { showSecretManagementDialog = true },
                enabled = !isStreaming,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Gerenciar credenciais (" + savedSecrets.size + ")")
            }
        }

        ChatScreenComposer(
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
            modelLabel = formatModelFriendly(config.model),
            onOpenModelPicker = onOpenModelPicker,
        )
        }
    }

    if (showSecretRequestDialog && pendingSecretRequest != null) {
        SecretRequestDialog(
            request = pendingSecretRequest,
            onDismiss = { showSecretRequestDialog = false },
            onSubmit = { requestId, values ->
                val saved = onSubmitSecretRequest(requestId, values)
                if (saved) showSecretRequestDialog = false
                saved
            },
            onCancel = { requestId ->
                onCancelSecretRequest(requestId)
                showSecretRequestDialog = false
            },
        )
    }

    if (showSecretManagementDialog) {
        SecretManagementDialog(
            secrets = savedSecrets,
            onDismiss = { showSecretManagementDialog = false },
            onDelete = onDeleteSavedSecret,
        )
    }

    ChatScreenSummarySheet(
        messages = messages,
        summaryTargetMessageId = summaryTargetMessageId,
        onDismiss = { summaryTargetMessageId = null },
    )
}
