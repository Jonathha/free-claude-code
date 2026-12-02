package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.LocalImageThumbnail
import com.example.ui.theme.FccUserBubbleDark
import com.example.ui.theme.FccUserBubbleLight
import com.example.ui.theme.LocalFccColors

@Composable
internal fun UserChatBubble(message: ChatUiMessage) {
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
                    shape = RoundedCornerShape(18.dp),
                    color = if (colors.isDark) FccUserBubbleDark else FccUserBubbleLight,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    SelectionContainer {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                            color = colors.textStrong,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}
