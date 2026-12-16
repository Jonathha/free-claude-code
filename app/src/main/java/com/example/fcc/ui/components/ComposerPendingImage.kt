package com.example.fcc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.config.PreparedImageAttachment

@Composable
internal fun ComposerPendingImage(
    pendingAttachment: PreparedImageAttachment,
    onRemoveImage: () -> Unit,
) {
    Box(modifier = Modifier.size(72.dp)) {
        LocalImageThumbnail(
            localPath = pendingAttachment.localPath,
            contentDescription = "Prévia da imagem selecionada",
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
        )
        Surface(
            shape = CircleShape,
            color = Color(0xCC111215),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(24.dp)
                .clickable(onClick = onRemoveImage)
                .testTag("remove_pending_image_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remover imagem",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
