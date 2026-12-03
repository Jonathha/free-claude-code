package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewDialogHeader(title: String, onDismiss: () -> Unit, onOpenBrowser: () -> Unit) {
    val colors = LocalFccColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(colors.panel).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onDismiss, Modifier.size(48.dp).testTag("preview_close_button")) {
            Icon(Icons.Default.Close, "Fechar prévia", tint = colors.textStrong)
        }
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = colors.textStrong, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("preview_header_title"))
        PreviewOverflowMenu(showOverflowMenu, { showOverflowMenu = false }, { showOverflowMenu = true }, onOpenBrowser)
    }
}
