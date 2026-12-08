package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun SidebarConversationTexts(
    conv: ChatConversationSummary,
    isActive: Boolean,
    dateFmt: SimpleDateFormat,
) {
    val colors = LocalFccColors.current
    val formattedDate = remember(dateFmt, conv.updatedAtMs) { dateFmt.format(Date(conv.updatedAtMs)) }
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
        text = "$formattedDate • ${conv.messageCount} msg",
        style = MaterialTheme.typography.labelSmall,
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
