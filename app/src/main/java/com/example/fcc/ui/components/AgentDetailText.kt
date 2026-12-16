package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun AgentDetailText(label: String, body: String) {
    val colors = LocalFccColors.current
    if (label == "Descrição") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = colors.textStrong,
                modifier = Modifier.weight(0.4f))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.muted,
                modifier = Modifier.weight(0.6f))
        }
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.titleSmall, color = if (label == "Erro") colors.error else colors.muted)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = colors.panel,
            border = BorderStroke(1.dp, colors.lineStrong)) {
            SelectionContainer {
                Text(body.take(32_000) + if (body.length > 32_000) "\n[Visualização parcial]" else "",
                    style = MonoTextStyle.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = colors.textStrong, modifier = Modifier.padding(12.dp))
            }
        }
    }
}
