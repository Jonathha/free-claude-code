package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewLoadingOverlay() {
    val colors = LocalFccColors.current
    Box(Modifier.fillMaxSize().background(colors.panel).testTag("preview_loading_overlay"), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp), color = colors.muted, strokeWidth = 2.2.dp)
    }
}
