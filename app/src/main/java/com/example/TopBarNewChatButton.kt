package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun TopBarNewChatButton(onClick: () -> Unit) {
    val colors = LocalFccColors.current
    // O clip vem antes do clickable para o toque (ripple) ficar redondo, sem canto quadrado.
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.panelStrong)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("topbar_new_chat_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Nova conversa",
            tint = colors.textStrong,
            modifier = Modifier.size(20.dp),
        )
    }
}
