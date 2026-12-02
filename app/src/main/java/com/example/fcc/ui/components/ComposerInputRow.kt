package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposerInputRow(
    canSend: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    isStreaming: Boolean,
    isPreparingImage: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val expanded = focused || draft.isNotEmpty()
    val textMinHeight by animateDpAsState(
        targetValue = if (expanded) 64.dp else 32.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "composer_text_min_height",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        // O campo permanece na mesma posição da árvore Compose nos dois estados.
        // Assim, a transição não recria o BasicTextField nem perde foco/cursor.
        Box(modifier = Modifier.fillMaxWidth()) {
            ComposerTextField(
                draft = draft,
                onDraftChange = onDraftChange,
                isVoiceListening = isVoiceListening,
                canSend = canSend,
                isStreaming = isStreaming,
                onSend = onSend,
                minHeight = textMinHeight,
                onFocusChanged = { focused = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (expanded) Modifier
                        else Modifier.padding(start = 48.dp, end = 102.dp)
                    ),
                contentAlignment = if (expanded) Alignment.TopStart else Alignment.CenterStart,
            )

            if (!expanded) {
                ComposerControlsRow(
                    isStreaming = isStreaming,
                    isPreparingImage = isPreparingImage,
                    isVoiceListening = isVoiceListening,
                    voiceLevel = voiceLevel,
                    canSend = canSend,
                    onToggleVoice = onToggleVoice,
                    onPickImage = onPickImage,
                    onSend = onSend,
                    onStop = onStop,
                    modelLabel = modelLabel,
                    showModelPicker = false,
                    onOpenModelPicker = onOpenModelPicker,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        if (expanded) {
            ComposerControlsRow(
                isStreaming = isStreaming,
                isPreparingImage = isPreparingImage,
                isVoiceListening = isVoiceListening,
                voiceLevel = voiceLevel,
                canSend = canSend,
                onToggleVoice = onToggleVoice,
                onPickImage = onPickImage,
                onSend = onSend,
                onStop = onStop,
                modelLabel = modelLabel,
                showModelPicker = focused,
                onOpenModelPicker = onOpenModelPicker,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ComposerControlsRow(
    isStreaming: Boolean,
    isPreparingImage: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    canSend: Boolean,
    onToggleVoice: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modelLabel: String,
    showModelPicker: Boolean,
    onOpenModelPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ComposerPlusButton(
            isStreaming = isStreaming,
            isPreparingImage = isPreparingImage,
            onPickImage = onPickImage,
        )
        Box(
            modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            ComposerModelPickerVisibility(
                visible = showModelPicker && modelLabel.isNotBlank(),
                label = modelLabel,
                enabled = !isStreaming,
                onClick = onOpenModelPicker,
            )
        }
        ComposerMicButton(
            isVoiceListening = isVoiceListening,
            voiceLevel = voiceLevel,
            isStreaming = isStreaming,
            onToggleVoice = onToggleVoice,
        )
        Spacer(modifier = Modifier.width(6.dp))
        ComposerSendOrStopButton(
            isStreaming = isStreaming,
            canSend = canSend,
            onSend = onSend,
            onStop = onStop,
        )
    }
}

@Composable
private fun ComposerModelPickerVisibility(
    visible: Boolean,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + expandHorizontally(
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Start,
        ),
        exit = fadeOut(tween(100)) + shrinkHorizontally(
            animationSpec = tween(160, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Start,
        ),
    ) {
        ComposerModelChip(
            label = label,
            enabled = enabled,
            onClick = onClick,
        )
    }
}
