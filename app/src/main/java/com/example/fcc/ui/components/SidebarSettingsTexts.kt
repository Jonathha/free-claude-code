package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SidebarSettingsTexts(statusSubtitle: String, modifier: Modifier) {
    val colors = LocalFccColors.current
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = modifier) {
        Text(
            text = "Configurações",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textStrong,
        )
        Text(
            text = statusSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
