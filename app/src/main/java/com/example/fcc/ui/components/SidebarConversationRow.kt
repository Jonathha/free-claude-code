package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SidebarConversationRow(
    conv: ChatConversationSummary,
    isActive: Boolean,
    dateFmt: SimpleDateFormat,
    onSelectConversation: (String) -> Unit,
    menuOpen: Boolean,
    onShowMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val haptic = LocalHapticFeedback.current
    val rowColor by animateColorAsState(
        targetValue = if (isActive || menuOpen) colors.panelStrong else Color.Transparent,
        animationSpec = tween(140),
        label = "sidebar_conversation_highlight",
    )
    Box(modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = rowColor,
            border = if (isActive) BorderStroke(1.dp, colors.lineStrong) else null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .combinedClickable(
                        onClickLabel = "Abrir conversa",
                        onLongClickLabel = "Opções da conversa",
                        onClick = { onSelectConversation(conv.id) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onShowMenu()
                        },
                    )
                    .testTag("sidebar_conversation_${conv.id}")
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SidebarConversationTexts(conv = conv, isActive = isActive, dateFmt = dateFmt)
                }
                if (conv.isPinned) {
                    Icon(Icons.Default.PushPin, "Conversa fixada", tint = colors.muted, modifier = Modifier.size(14.dp))
                }
            }
        }
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                surface = colors.panelStrong,
                surfaceContainer = colors.panelStrong,
                onSurface = colors.textStrong,
            ),
            shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp)),
        ) {
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = onDismissMenu,
                modifier = Modifier.width(208.dp),
            ) {
                DropdownMenuItem(
                    text = { Text(if (conv.isPinned) "Desafixar" else "Fixar", color = colors.textStrong) },
                    onClick = onTogglePin,
                )
                DropdownMenuItem(text = { Text("Renomear", color = colors.textStrong) }, onClick = onRename)
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = colors.line,
                )
                DropdownMenuItem(text = { Text("Excluir", color = colors.error) }, onClick = onDelete)
            }
        }
    }
}
