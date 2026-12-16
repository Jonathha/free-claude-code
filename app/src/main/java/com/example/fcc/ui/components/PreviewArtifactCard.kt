package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.ui.theme.LocalFccColors

@Composable
fun PreviewArtifactCard(artifact: PreviewArtifactRecord, onOpenPreview: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    Surface(
        shape = RoundedCornerShape(14.dp), color = colors.card,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenPreview).testTag("preview_artifact_card"),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PreviewArtifactIcon()
            PreviewArtifactTitle(artifact.title, Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, "Abrir prévia", tint = colors.muted, modifier = Modifier.size(20.dp))
        }
    }
}
