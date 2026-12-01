package com.example.fcc.ui.screens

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
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.ui.components.ExclusiveGeneratingIndicator
import com.example.fcc.ui.components.FluidChatComposer
import com.example.fcc.ui.components.LocalImageThumbnail
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.flow.distinctUntilChanged

private val STARTER_PROMPTS = listOf(
    "Explique computação quântica de forma simples",
    "Crie uma função em Kotlin limpa com corrotinas",
    "Me ajude a organizar minhas tarefas de hoje",
    "Resuma os pontos principais de um texto",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    config: FccConfig,
    messages: List<ChatUiMessage>,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    onAttachImageUri: (android.net.Uri?) -> Unit,
    onRemovePendingImage: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenAdvancedProviders: () -> Unit,
) {
    val colors = LocalFccColors.current
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    var shouldAutoScroll by remember { mutableStateOf(true) }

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

    // Track manual user scrolling: if user scrolls up away from the bottom, stop forcing scroll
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

    // Keep following streamed tokens smoothly only while auto-scroll is active
    val lastTextLen = messages.lastOrNull()?.text?.length ?: 0
    val lastThinkLen = messages.lastOrNull()?.thinking?.length ?: 0
    LaunchedEffect(lastTextLen, lastThinkLen, isStreaming) {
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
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
                            )
                        }
                    }
                }
            }
        }

        FluidChatComposer(
            draft = draft,
            onDraftChange = { draft = it },
            pendingAttachment = pendingAttachment,
            isPreparingImage = isPreparingImage,
            isStreaming = isStreaming,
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
}

@Composable
private fun UserChatBubble(message: ChatUiMessage) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            if (!message.imagePath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.panelStrong,
                    border = BorderStroke(1.dp, colors.lineStrong),
                ) {
                    LocalImageThumbnail(
                        localPath = message.imagePath,
                        contentDescription = "Imagem enviada",
                        modifier = Modifier
                            .size(width = 210.dp, height = 160.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
            if (message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 6.dp,
                    ),
                    color = colors.panelStrong,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    SelectionContainer {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                            color = colors.textStrong,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantChatBubble(
    message: ChatUiMessage,
    onConnectAccount: () -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    var showThinking by remember(message.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            if (message.isStreaming && message.text.isBlank()) {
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
            val waitingFirstToken = message.isStreaming && message.text.isEmpty() && message.thinking.isEmpty()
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
                SelectionContainer {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                        color = colors.textStrong,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (!message.isStreaming && message.text.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(message.text)) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar resposta",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

fun formatModelFriendly(modelRef: String): String {
    val provider = modelRef.substringBefore('/', "")
    val model = modelRef.substringAfter('/')
    val providerLabel = when (provider) {
        "openai" -> "ChatGPT"
        "gemini" -> "Gemini"
        "nvidia_nim" -> "NIM"
        "groq" -> "Groq"
        "open_router", "openrouter" -> "OpenRouter"
        else -> provider.replaceFirstChar { it.uppercase() }
    }
    return if (providerLabel.isBlank()) model else "$providerLabel • $model"
}
