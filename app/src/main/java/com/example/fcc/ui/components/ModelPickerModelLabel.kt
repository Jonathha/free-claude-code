package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelPickerModelLabel(ref: String, selected: Boolean, modifier: androidx.compose.ui.Modifier) {
    val colors = LocalFccColors.current
    Column(modifier) {
        Text(
            ref.substringAfter('/'), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.textStrong, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(ref.substringBefore('/'), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}
