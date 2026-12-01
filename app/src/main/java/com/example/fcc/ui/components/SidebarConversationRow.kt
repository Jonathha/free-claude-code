package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
    onDeleteConversation: (String) -> Unit,
) {
    val colors = LocalFccColors.current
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
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SidebarConversationTexts(conv = conv, isActive = isActive, dateFmt = dateFmt)
            }
            IconButton(onClick = { onDeleteConversation(conv.id) }, modifier = Modifier.size(40.dp)) {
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
