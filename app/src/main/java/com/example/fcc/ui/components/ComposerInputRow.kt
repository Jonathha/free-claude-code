package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.util.lerp

@OptIn(ExperimentalLayoutApi::class)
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
    onCancelVoice: () -> Unit,
    onSendVoice: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val expanded = !isVoiceListening && (focused || draft.isNotEmpty())
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isVoiceListening) {
        if (isVoiceListening) {
            focused = false
            focusManager.clearFocus(force = true)
        }
    }
    val isImeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(focused, isImeVisible) {
        if (!focused) {
            wasImeVisible = false
        } else if (isImeVisible) {
            wasImeVisible = true
        } else if (wasImeVisible) {
            wasImeVisible = false
            focusManager.clearFocus(force = true)
        }
    }
    val bodyLineHeight = MaterialTheme.typography.bodyLarge.lineHeight
    val lineHeightDp = with(LocalDensity.current) {
        if (bodyLineHeight.isSpecified) bodyLineHeight.toDp() else 22.dp
    }
    val expandProgress = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "composer_expand_progress",
    )

    if (isVoiceListening && !isStreaming) {
        ComposerVoiceCaptureRow(
            voiceLevel = voiceLevel,
            canSend = canSend && !isStreaming,
            onCancel = onCancelVoice,
            onStop = onToggleVoice,
            onSend = onSendVoice,
        )
        return
    }

    // Largura estável durante o foco: evita o salto de medida do BasicTextField.
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            ComposerTextField(
                draft = draft,
                onDraftChange = onDraftChange,
                isVoiceListening = isVoiceListening,
                canSend = canSend,
                isStreaming = isStreaming,
                onSend = onSend,
                minHeight = 36.dp,
                topPadding = 8.dp,
                onFocusChanged = { focused = it },
                contentAlignment = Alignment.TopStart,
                modifier = Modifier.drawWithContent {
                    // O campo mantém sua medida, mas não desenha sob os botões
                    // enquanto os controles ainda dividem a mesma linha.
                    val hidden = 134.dp.toPx() * (1f - expandProgress.value.coerceIn(0f, 1f))
                    val right = (size.width - hidden).coerceAtLeast(0f)
                    clipRect(right = right) { this@drawWithContent.drawContent() }
                },
            )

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
                showModelPicker = expanded,
                onOpenModelPicker = onOpenModelPicker,
            )
        },
    ) { measurables, constraints ->
        val p = expandProgress.value.coerceIn(0f, 1f)
        val maxWidth = constraints.maxWidth
        val compactStartPx = 50.dp.roundToPx()
        val expandedInsetPx = 10.dp.roundToPx()
        val expandedBottomReservePx = 51.dp.roundToPx()
        val textTopInsetPx = 8.dp.roundToPx()
        val lineHeightPx = lineHeightDp.roundToPx()

        val textMaxWidth = (maxWidth - expandedInsetPx * 2).coerceAtLeast(0)
        val textPlaceable = measurables[0].measure(
            constraints.copy(minWidth = textMaxWidth, maxWidth = textMaxWidth),
        )
        val controlsPlaceable = measurables[1].measure(
            constraints.copy(minWidth = maxWidth, maxWidth = maxWidth),
        )

        val compactYOffset = ((controlsPlaceable.height - lineHeightPx) / 2 - textTopInsetPx).coerceAtLeast(0)
        val compactHeight = maxOf(controlsPlaceable.height, textPlaceable.height)
        val expandedHeight = textPlaceable.height + expandedBottomReservePx
        val totalHeight = lerp(compactHeight, expandedHeight, p)

        val textX = lerp(compactStartPx, expandedInsetPx, p)
        val textY = lerp(compactYOffset, 0, p)

        layout(maxWidth, totalHeight) {
            textPlaceable.placeRelative(textX, textY)
            controlsPlaceable.placeRelative(0, totalHeight - controlsPlaceable.height)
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
            isPreparingImage = isPreparingImage,
            onToggleVoice = onToggleVoice,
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
        enter = fadeIn(tween(120)) + expandHorizontally(
            animationSpec = tween(150, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Start,
        ),
        exit = fadeOut(tween(90)) + shrinkHorizontally(
            animationSpec = tween(130, easing = FastOutSlowInEasing),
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
