package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat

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
) {
    val colors = LocalFccColors.current
    Box(Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isActive) colors.panelStrong else Color.Transparent,
            border = if (isActive) BorderStroke(1.dp, colors.lineStrong) else null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                        .clickable(onClickLabel = "Opções da conversa", onClick = onShowMenu)
                        .testTag("sidebar_conversation_${conv.id}")
                        .padding(vertical = 10.dp),
                ) {
                    SidebarConversationTexts(conv = conv, isActive = isActive, dateFmt = dateFmt)
                }
                if (conv.isPinned) {
                    Icon(Icons.Default.PushPin, "Conversa fixada", tint = colors.muted, modifier = Modifier.size(14.dp))
                }
                IconButton(
                    onClick = { onSelectConversation(conv.id) },
                    modifier = Modifier.size(48.dp).testTag("sidebar_open_${conv.id}"),
                ) {
                    Icon(Icons.Default.KeyboardArrowRight, "Abrir conversa", tint = colors.muted, modifier = Modifier.size(20.dp))
                }
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            modifier = Modifier.width(184.dp),
        ) {
            DropdownMenuItem(
                text = { Text(if (conv.isPinned) "Desafixar" else "Fixar", color = colors.textStrong) },
                onClick = onTogglePin,
            )
            DropdownMenuItem(text = { Text("Renomear", color = colors.textStrong) }, onClick = onRename)
            DropdownMenuItem(text = { Text("Excluir", color = colors.error) }, onClick = onDelete)
        }
    }
}
