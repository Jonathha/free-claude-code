package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun CodeBlockCopyButton(
    copied: Boolean,
    colors: FccSemanticColors,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCopy() }
            .testTag("code_block_copy_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = if (copied) "Copiado" else "Copiar código",
                tint = if (copied) colors.accent else colors.textStrong,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = if (copied) "Copiado" else "Copiar",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                color = if (copied) colors.accent else colors.textStrong,
                maxLines = 1,
            )
        }
    }
}
