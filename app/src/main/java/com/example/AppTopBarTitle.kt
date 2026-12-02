package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.screens.formatModelFriendly
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AppTopBarTitle(config: FccConfig, onOpenPicker: () -> Unit) {
    val colors = LocalFccColors.current
    Surface(
        shape = CircleShape,
        color = colors.panelStrong.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .clickable { onOpenPicker() }
            .testTag("topbar_model_picker"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = formatModelFriendly(config.model),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Selecionar modelo",
                tint = colors.muted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
