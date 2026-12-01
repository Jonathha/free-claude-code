package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerPlusButton(
    isStreaming: Boolean,
    isPreparingImage: Boolean,
    onPickImage: () -> Unit,
) {
    val colors = LocalFccColors.current
    var showPlusMenu by remember { mutableStateOf(false) }
    Box(modifier = Modifier.padding(bottom = 1.dp)) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.panelStrong)
                .clickable(enabled = !isStreaming && !isPreparingImage) { showPlusMenu = true }
                .semantics { contentDescription = "Anexar conteúdo" }
                .testTag("composer_plus_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = colors.textStrong,
                modifier = Modifier.size(20.dp),
            )
        }
        ComposerPlusMenu(
            expanded = showPlusMenu,
            onDismiss = { showPlusMenu = false },
            onPickImage = {
                showPlusMenu = false
                onPickImage()
            },
        )
    }
}
