package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.config.PreparedImageAttachment

@Composable
internal fun ComposerAttachmentPreview(
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    onRemoveImage: () -> Unit,
) {
    AnimatedVisibility(
        visible = pendingAttachment != null || isPreparingImage,
        enter = fadeIn(tween(150)) + expandVertically(tween(180)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isPreparingImage) {
                ComposerPreparingImage()
            } else if (pendingAttachment != null) {
                ComposerPendingImage(pendingAttachment = pendingAttachment, onRemoveImage = onRemoveImage)
            }
        }
    }
}
