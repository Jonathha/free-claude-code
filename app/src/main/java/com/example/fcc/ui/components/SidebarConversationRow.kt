package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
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
    rowWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val haptic = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val rowColor by animateColorAsState(
        targetValue = if (isActive || menuOpen || pressed) colors.panelStrong else Color.Transparent,
        animationSpec = tween(140),
        label = "sidebar_conversation_highlight",
    )
    Box(modifier.fillMaxWidth()) {
        val menuWidth = minOf(208.dp, rowWidth)
        val menuOffset = DpOffset((rowWidth - menuWidth).coerceAtLeast(0.dp), 0.dp)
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
                        interactionSource = interactions,
                        indication = null,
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
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            modifier = Modifier.width(menuWidth).testTag("sidebar_conversation_menu"),
            offset = menuOffset,
            shape = RoundedCornerShape(14.dp),
            containerColor = colors.panelStrong,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, colors.lineStrong),
        ) {
            DropdownMenuItem(
                text = { Text(if (conv.isPinned) "Desafixar" else "Fixar", color = colors.textStrong) },
                leadingIcon = { Icon(if (conv.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    null, tint = colors.textStrong, modifier = Modifier.size(20.dp)) },
                onClick = onTogglePin,
            )
            DropdownMenuItem(
                text = { Text("Renomear", color = colors.textStrong) },
                leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = colors.textStrong, modifier = Modifier.size(20.dp)) },
                onClick = onRename,
            )
            DropdownMenuItem(
                text = { Text("Excluir", color = colors.error) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = colors.error, modifier = Modifier.size(20.dp)) },
                onClick = onDelete,
            )
        }
    }
}
