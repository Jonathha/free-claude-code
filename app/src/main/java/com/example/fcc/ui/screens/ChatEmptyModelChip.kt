package com.example.fcc.ui.screens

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
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatEmptyModelChip(
    config: FccConfig,
    onOpenModelPicker: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(
        shape = CircleShape,
        color = colors.panel,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = Modifier
            .clickable(onClick = onOpenModelPicker)
            .testTag("chat_empty_model_chip"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                contentDescription = "Trocar modelo",
                tint = colors.muted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
