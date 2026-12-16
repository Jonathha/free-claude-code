package com.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

private const val BACK_SVG_PATH = "M19 12H5m7-7-7 7 7 7"
private const val SAVE_SVG_PATH = "m5 12 4 4L19 6"
private const val ADD_SVG_PATH = "M12 5v14M5 12h14"

@Composable
internal fun SettingsNativeHeader(
    title: String,
    onBack: () -> Unit,
    onSave: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsHeaderAction("Voltar", BACK_SVG_PATH, onBack)
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
        if (onSave != null) SettingsHeaderAction("Salvar", SAVE_SVG_PATH, onSave)
        if (onAdd != null) SettingsHeaderAction("Adicionar credencial", ADD_SVG_PATH, onAdd)
    }
}

@Composable
private fun SettingsHeaderAction(label: String, svgPath: String, onClick: () -> Unit) {
    val colors = LocalFccColors.current
    val path = remember(svgPath) { PathParser().parsePathString(svgPath).toPath() }
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).background(colors.card, CircleShape)
            .semantics { contentDescription = label },
    ) {
        Canvas(Modifier.size(22.dp)) {
            scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
                drawPath(path, colors.textStrong, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
