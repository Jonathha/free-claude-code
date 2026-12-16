package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.config.PreparedImageAttachment

@Composable
internal fun ComposerShell(
    draft: String,
    onDraftChange: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onSendVoice: () -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
    editFocusKey: String? = null,
    editHasImage: Boolean = false,
    editHeader: (@Composable () -> Unit)? = null,
    modelEffortLabel: String = "",
) {
    val canSend = (draft.isNotBlank() || pendingAttachment != null || editHasImage) && !isPreparingImage
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        ComposerSurface {
            editHeader?.invoke()
            ComposerAttachmentPreview(
                pendingAttachment = pendingAttachment,
                isPreparingImage = isPreparingImage,
                onRemoveImage = onRemoveImage,
            )
            ComposerInputRow(
                canSend = canSend,
                draft = draft,
                onDraftChange = onDraftChange,
                isStreaming = isStreaming,
                isPreparingImage = isPreparingImage,
                isVoiceListening = isVoiceListening,
                voiceLevel = voiceLevel,
                onToggleVoice = onToggleVoice,
                onCancelVoice = onCancelVoice,
                onSendVoice = onSendVoice,
                onPickImage = onPickImage,
                onSend = onSend,
                onStop = onStop,
                modelLabel = modelLabel,
                modelEffortLabel = modelEffortLabel,
                onOpenModelPicker = onOpenModelPicker,
                editFocusKey = editFocusKey,
            )
        }
    }
}
