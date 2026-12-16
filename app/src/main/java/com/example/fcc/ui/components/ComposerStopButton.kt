package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerStopButton(onStop: () -> Unit) {
    val colors = LocalFccColors.current
    Box(
        modifier = Modifier
            .padding(bottom = 1.dp)
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .background(colors.panelStrong)
            .clickable(onClick = onStop)
            .semantics { contentDescription = "Parar resposta" }
            .testTag("chat_stop_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Stop,
            contentDescription = null,
            tint = colors.textStrong,
            modifier = Modifier.size(18.dp),
        )
    }
}
