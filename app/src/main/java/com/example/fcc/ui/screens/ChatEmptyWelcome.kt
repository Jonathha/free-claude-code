package com.example.fcc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatEmptyWelcome() {
    val colors = LocalFccColors.current
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(colors.panelStrong),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(26.dp),
        )
    }
    Text(
        text = "Como posso ajudar?",
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textStrong,
        textAlign = TextAlign.Center,
    )
}
