package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerPlusMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
) {
    val colors = LocalFccColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, (-8).dp),
        containerColor = colors.panelStrong,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.lineStrong),
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = "Enviar imagem",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textStrong,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = colors.textStrong,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onPickImage,
            modifier = Modifier.testTag("menu_send_image"),
        )
    }
}
