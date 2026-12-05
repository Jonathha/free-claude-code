package com.example.fcc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatTextSelectionDialog(text: String, onDismiss: () -> Unit) {
    val colors = LocalFccColors.current
    val html = remember(text, colors) { chatSelectionHtml(text, colors.bg, colors.textStrong) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        ChatMessageLocalWebView(html, Modifier.fillMaxSize().background(colors.bg)) {
            if (it == "close") onDismiss()
        }
    }
}
