package com.example.fcc.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.LocalImageThumbnail
import com.example.ui.theme.FccUserBubbleDark
import com.example.ui.theme.FccUserBubbleLight
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UserChatBubble(
    message: ChatUiMessage,
    onSelectText: (String) -> Unit = {},
    onEdit: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember(message.id) { mutableStateOf(false) }
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Box {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.layout { measurable, constraints ->
                val limit = minOf((constraints.maxWidth * 0.83f).toInt(), 560.dp.roundToPx())
                    .coerceAtLeast(constraints.minWidth)
                val child = measurable.measure(constraints.copy(maxWidth = limit))
                layout(child.width, child.height) { child.placeRelative(0, 0) }
            },
        ) {
            if (!message.imagePath.isNullOrBlank()) {
                Surface(
                    modifier = if (message.text.isNotBlank() || onEdit != null) {
                        Modifier.combinedClickable(
                            onClick = {},
                            onLongClickLabel = "Opções da mensagem",
                            onLongClick = { menuOpen = true },
                        )
                    } else Modifier,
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
                val pressSource = remember { MutableInteractionSource() }
                val pressed by pressSource.collectIsPressedAsState()
                val pressAlpha = animateFloatAsState(
                    targetValue = if (pressed) 0.08f else 0f,
                    animationSpec = tween(durationMillis = if (pressed) 95 else 160),
                    label = "user_bubble_press",
                )
                Box {
                    Surface(
                        modifier = Modifier.combinedClickable(
                            interactionSource = pressSource,
                            indication = null,
                            onClick = {},
                            onLongClickLabel = "Opções da mensagem",
                            onLongClick = { menuOpen = true },
                        ),
                        shape = RoundedCornerShape(20.dp),
                        color = if (colors.isDark) FccUserBubbleDark else FccUserBubbleLight,
                    ) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                            color = colors.textStrong,
                            modifier = Modifier
                                .drawBehind {
                                    val alpha = pressAlpha.value
                                    if (alpha > 0f) drawRect(colors.textStrong.copy(alpha = alpha))
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
            if (menuOpen) {
                ChatMessageMenu(
                    hasText = message.text.isNotBlank(),
                    onDismiss = { menuOpen = false },
                    onCopy = { clipboard.setText(AnnotatedString(message.text)) },
                    onSelect = { onSelectText(message.text) },
                    onEdit = onEdit,
                )
            }
        }
    }
}
