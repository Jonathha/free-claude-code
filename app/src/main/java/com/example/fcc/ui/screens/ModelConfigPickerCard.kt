package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.FccSectionCard
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelConfigPickerCard(config: FccConfig, onOpen: () -> Unit) {
    val colors = LocalFccColors.current
    FccSectionCard(
        title = "Seletor /model do Claude Code",
        subtitle = "Troque o modelo e o esforço sem reiniciar o proxy",
        trailing = {
            StatusPill(label = config.reasoningPolicy.label, tone = StatusTone.SUCCESS)
        },
    ) {
        Text(
            text = config.model,
            style = MaterialTheme.typography.titleMedium,
            color = colors.accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onOpen,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_model_picker_button"),
        ) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Abrir Seletor /model")
        }
    }
}
