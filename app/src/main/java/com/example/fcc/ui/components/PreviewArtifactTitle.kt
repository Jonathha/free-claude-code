package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewArtifactTitle(title: String, modifier: Modifier) {
    val colors = LocalFccColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = colors.textStrong,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Prévia", style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1)
    }
}
