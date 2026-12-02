package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun TopBarNewChatButton(onClick: () -> Unit) {
    val colors = LocalFccColors.current
    Surface(
        shape = CircleShape,
        color = colors.panelStrong.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .size(40.dp)
            .clickable { onClick() }
            .testTag("topbar_new_chat_button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Nova conversa",
                tint = colors.textStrong,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
