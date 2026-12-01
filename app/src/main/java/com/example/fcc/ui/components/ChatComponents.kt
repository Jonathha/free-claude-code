package com.example.fcc.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Custom minimalist top-left sidebar trigger modeled after ChatGPT's refined two-bar glyph
 * with subtle state-driven stroke animation and comfortable 48.dp touch target.
 */
@Composable
fun SidebarToggleButton(
    isDrawerOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val progress by animateFloatAsState(
        targetValue = if (isDrawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sidebar_icon_morph",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.panelStrong.copy(alpha = 0.72f))
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = "Abrir barra lateral" }
            .testTag("topbar_sidebar_button"),
        contentAlignment = Alignment.Center,
    ) {
        val strokeColor = colors.textStrong
        Canvas(modifier = Modifier.size(18.dp)) {
            val strokePx = 1.9.dp.toPx()
            val topY = size.height * 0.34f
            val bottomY = size.height * 0.66f
            val startX = size.width * 0.12f
            val topEndX = size.width * (0.88f - 0.14f * progress)
            val bottomEndX = size.width * (0.58f + 0.24f * progress)

            drawLine(
                color = strokeColor,
                start = Offset(startX, topY),
                end = Offset(topEndX, topY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = strokeColor,
                start = Offset(startX + size.width * 0.06f * progress, bottomY),
                end = Offset(bottomEndX, bottomY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Discreet, exclusive breathing pulse indicator shown before the first streamed token arrives.
 * Uses a calm concentric breath rather than generic bouncing dots or decorative sparkles.
 */
@Composable
fun ExclusiveGeneratingIndicator(
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val transition = rememberInfiniteTransition(label = "ai_generating_breath")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_phase",
    )

    val coreColor = colors.textStrong
    val ringColor = colors.accent

    Canvas(
        modifier = modifier
            .size(18.dp)
            .semantics { contentDescription = "Gerando resposta" }
            .testTag("ai_generating_indicator"),
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f
        val coreRadius = maxR * (0.34f + 0.16f * phase)
        val haloRadius = maxR * (0.62f + 0.28f * phase)

        drawCircle(
            color = ringColor.copy(alpha = 0.34f - 0.18f * phase),
            radius = haloRadius,
            center = center,
            style = Stroke(width = 1.4.dp.toPx()),
        )
        drawCircle(
            color = coreColor.copy(alpha = 0.72f + 0.25f * phase),
            radius = coreRadius,
            center = center,
        )
    }
}

/**
 * Navigation drawer content: scrollable conversations list with active state +
 * anchored bottom Settings footer that always stays visible and respects safe insets.
 */
@Composable
fun ChatSidebarDrawerContent(
    conversations: List<ChatConversationSummary>,
    activeConversationId: String?,
    statusSubtitle: String,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalFccColors.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    ModalDrawerSheet(
        drawerContainerColor = colors.panel,
        drawerContentColor = colors.textStrong,
        modifier = Modifier
            .widthIn(min = 272.dp, max = 320.dp)
            .fillMaxHeight()
            .testTag("chat_sidebar_drawer"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Drawer Header + New Chat trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Conversas",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textStrong,
                )
                Surface(
                    shape = CircleShape,
                    color = colors.panelStrong,
                    border = BorderStroke(1.dp, colors.lineStrong),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onNewChat)
                        .testTag("sidebar_new_chat_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = colors.textStrong,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Nova",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textStrong,
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.line)

            // Independent scrollable history area
            if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Suas conversas salvas aparecerão aqui.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val isActive = conv.id == activeConversationId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) colors.panelStrong else Color.Transparent,
                            border = if (isActive) BorderStroke(1.dp, colors.lineStrong) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectConversation(conv.id) }
                                .testTag("sidebar_conversation_${conv.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isActive) colors.textStrong else colors.textStrong.copy(alpha = 0.86f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${dateFmt.format(Date(conv.updatedAtMs))} • ${conv.messageCount} msg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.muted,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteConversation(conv.id) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Excluir conversa",
                                        tint = colors.muted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Anchored Bottom Footer — Settings always visible, safe from list growth & insets
            HorizontalDivider(color = colors.line)
            Surface(
                color = colors.panel,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSettings)
                    .testTag("sidebar_settings_button"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.panelStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = colors.textStrong,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Configurações",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textStrong,
                        )
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fluid ChatGPT-style bottom composer with:
 * - "+" button opening a single-option compact menu ("Enviar imagem")
 * - Optional attached image preview + remove action
 * - Smooth vertical expansion up to max height, then internal vertical scrolling
 * - Smooth collapse back to single-line height on submit
 */
@Composable
fun FluidChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean = false,
    voiceLevel: Float = 0f,
    onToggleVoice: () -> Unit = {},
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    var showPlusMenu by remember { mutableStateOf(false) }
    val textScrollState = rememberScrollState()

    // Reset internal scroll when draft clears; keep newest spoken/typed line in view while growing
    LaunchedEffect(draft.isEmpty()) {
        if (draft.isEmpty() && textScrollState.value != 0) {
            textScrollState.scrollTo(0)
        }
    }
    LaunchedEffect(draft.length, isVoiceListening) {
        if (isVoiceListening && textScrollState.maxValue > 0) {
            textScrollState.animateScrollTo(textScrollState.maxValue)
        }
    }

    val canSend = (draft.isNotBlank() || pendingAttachment != null) && !isPreparingImage
    val sendBg by animateColorAsState(
        targetValue = if (canSend) colors.textStrong else colors.panelStrong,
        animationSpec = tween(160),
        label = "send_btn_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isVoiceListening) colors.orange.copy(alpha = 0.78f) else colors.lineStrong,
        animationSpec = tween(180),
        label = "composer_border_color",
    )
    val micPulseScale by animateFloatAsState(
        targetValue = if (isVoiceListening) 1f + (voiceLevel.coerceIn(0f, 1f) * 0.24f) else 1f,
        animationSpec = tween(90),
        label = "mic_pulse_scale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.input,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                // Image attachment preview (if selected or loading)
                AnimatedVisibility(
                    visible = pendingAttachment != null || isPreparingImage,
                    enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isPreparingImage) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.panelStrong),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accent,
                                )
                            }
                            Text(
                                text = "Preparando imagem...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        } else if (pendingAttachment != null) {
                            Box(modifier = Modifier.size(72.dp)) {
                                LocalImageThumbnail(
                                    localPath = pendingAttachment.localPath,
                                    contentDescription = "Prévia da imagem selecionada",
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC111215),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(24.dp)
                                        .clickable(onClick = onRemoveImage)
                                        .testTag("remove_pending_image_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remover imagem",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom row: "+" button | Expanding text field | Mic button | Send / Stop button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Box(modifier = Modifier.padding(bottom = 1.dp)) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.panelStrong)
                                .clickable(enabled = !isStreaming && !isPreparingImage) {
                                    showPlusMenu = true
                                }
                                .semantics { contentDescription = "Anexar conteúdo" }
                                .testTag("composer_plus_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = colors.textStrong,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = showPlusMenu,
                            onDismissRequest = { showPlusMenu = false },
                            offset = DpOffset(0.dp, (-8).dp),
                            containerColor = colors.panelStrong,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.lineStrong),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Enviar imagem",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textStrong,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = null,
                                        tint = colors.textStrong,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showPlusMenu = false
                                    onPickImage()
                                },
                                modifier = Modifier.testTag("menu_send_image"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp, max = 152.dp)
                            .verticalScroll(textScrollState)
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = if (isVoiceListening) "Ouvindo você falar..." else "Pergunte qualquer coisa",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isVoiceListening) colors.orange else colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = onDraftChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = colors.textStrong,
                            ),
                            cursorBrush = SolidColor(colors.orange),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Default,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (canSend && !isStreaming) onSend()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_composer_input"),
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Microphone button with smooth real-time audio pulse ring
                    Box(
                        modifier = Modifier
                            .padding(bottom = 1.dp)
                            .minimumInteractiveComponentSize()
                            .size(38.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isVoiceListening) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .graphicsLayer {
                                        scaleX = micPulseScale
                                        scaleY = micPulseScale
                                    }
                                    .clip(CircleShape)
                                    .background(colors.orange.copy(alpha = 0.24f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isVoiceListening) colors.orange else colors.panelStrong
                                )
                                .clickable(enabled = !isStreaming, onClick = onToggleVoice)
                                .semantics {
                                    contentDescription = if (isVoiceListening) "Parar ditado por voz" else "Ditado por voz"
                                }
                                .testTag("composer_mic_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isVoiceListening) Color.White else colors.muted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (isStreaming) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 1.dp)
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.panelStrong)
                                .clickable(onClick = onStop)
                                .semantics { contentDescription = "Parar resposta" }
                                .testTag("chat_stop_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = null,
                                tint = colors.textStrong,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 1.dp)
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(sendBg)
                                .clickable(enabled = canSend, onClick = onSend)
                                .semantics { contentDescription = "Enviar mensagem" }
                                .testTag("chat_send_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = if (canSend) colors.bg else colors.muted,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LocalImageThumbnail(
    localPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = localPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(localPath)
                if (!f.exists()) null
                else {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(localPath, opts)?.asImageBitmap()
                        ?: BitmapFactory.decodeFile(localPath)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(colors.panelStrong),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = contentDescription,
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
