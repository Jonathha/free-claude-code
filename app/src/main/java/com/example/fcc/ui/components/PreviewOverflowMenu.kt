package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewOverflowMenu(expanded: Boolean, onDismiss: () -> Unit, onExpand: () -> Unit, onOpenBrowser: () -> Unit) {
    val colors = LocalFccColors.current
    Box {
        IconButton(onExpand, Modifier.size(48.dp).testTag("preview_more_button")) {
            Icon(Icons.Default.MoreVert, "Mais opções da prévia", tint = colors.textStrong)
        }
        DropdownMenu(expanded, onDismiss, containerColor = colors.panelStrong, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, colors.lineStrong)) {
            DropdownMenuItem(
                text = { Text("Abrir no navegador", style = MaterialTheme.typography.bodyMedium, color = colors.textStrong) },
                leadingIcon = { Icon(Icons.Default.OpenInBrowser, null, tint = colors.textStrong, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onOpenBrowser() }, modifier = Modifier.testTag("preview_open_browser_item"),
            )
        }
    }
}
