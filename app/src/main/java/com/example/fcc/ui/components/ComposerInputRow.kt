package com.example.fcc.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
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
    editFocusKey: String? = null,
    modelEffortLabel: String = "",
) {
    val (editor, publishDraft) = rememberComposerEditor(draft, editFocusKey, onDraftChange)
    var focused by remember { mutableStateOf(false) }
    var needsExpandedSpace by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(isVoiceListening) {
        if (isVoiceListening) {
            focused = false
            focusManager.clearFocus(force = true)
        }
    }
    // O destino do IME muda no início da animação de ocultação, sem aguardar o fim.
    val density = LocalDensity.current
    val imeTargetVisible = WindowInsets.imeAnimationTarget.getBottom(density) > 0
    var wasImeVisible by remember { mutableStateOf(false) }
    val keyboardDismissed = focused && wasImeVisible && !imeTargetVisible
    val showModelPicker = focused && !keyboardDismissed && !isVoiceListening
    val expanded = !isVoiceListening && (editFocusKey != null || showModelPicker || (editor.text.isNotEmpty() && needsExpandedSpace))
    LaunchedEffect(focused, imeTargetVisible) {
        if (!focused) {
            wasImeVisible = false
        } else if (imeTargetVisible) {
            wasImeVisible = true
        } else if (wasImeVisible) {
            focusManager.clearFocus(force = true)
        }
    }
    val bodyLineHeight = MaterialTheme.typography.bodyLarge.lineHeight
    val lineHeightDp = with(density) {
        if (bodyLineHeight.isSpecified) bodyLineHeight.toDp() else 22.dp
    }
    // Uma mola sem overshoot mantém a velocidade ao inverter a animação.
    val expandProgress = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f),
        label = "composer_expand_progress",
    )
    val chipReady by remember { derivedStateOf { expandProgress.value > 0.6f } }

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
        modifier = Modifier.fillMaxWidth().then(
            if (editFocusKey != null) Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f),
                alignment = Alignment.BottomCenter,
            ) else Modifier,
        ).clipToBounds().testTag("composer_input_row"),
        content = {
            ComposerTextField(
                editor = editor,
                isVoiceListening = isVoiceListening,
                minHeight = 36.dp,
                topPadding = 8.dp,
                onFocusChanged = { focused = it },
                onNeedsExpandedSpace = { needed ->
                    if (needsExpandedSpace != needed) needsExpandedSpace = needed
                },
                contentAlignment = Alignment.TopStart,
                editFocusKey = editFocusKey,
                modifier = Modifier.drawWithContent {
                    // O campo mantém sua medida, mas não desenha sob os botões
                    // enquanto os controles ainda dividem a mesma linha.
                    val hidden = 82.dp.toPx() * (1f - expandProgress.value.coerceIn(0f, 1f))
                    val right = (size.width - hidden).coerceAtLeast(0f)
                    clipRect(right = right) { this@drawWithContent.drawContent() }
                },
            )

            ComposerControlsRow(
                isStreaming = isStreaming,
                isPreparingImage = isPreparingImage,
                canSend = canSend,
                onToggleVoice = { publishDraft(); onToggleVoice() },
                onPickImage = onPickImage,
                onSend = { publishDraft(); onSend() },
                onStop = onStop,
                modelLabel = modelLabel,
                modelEffortLabel = modelEffortLabel,
                showModelPicker = showModelPicker && chipReady,
                onOpenModelPicker = {
                    publishDraft()
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onOpenModelPicker()
                },
                editing = editFocusKey != null,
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
        val compactHeight = controlsPlaceable.height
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
    canSend: Boolean,
    onToggleVoice: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modelLabel: String,
    modelEffortLabel: String,
    showModelPicker: Boolean,
    onOpenModelPicker: () -> Unit,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 49.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ComposerPlusButton(
            isStreaming = isStreaming || editing,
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
                effortLabel = modelEffortLabel,
                enabled = !isStreaming,
                onClick = onOpenModelPicker,
            )
        }
        ComposerSendOrStopButton(
            isStreaming = isStreaming,
            canSend = canSend,
            isPreparingImage = isPreparingImage || editing,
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
    effortLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    if (visible) {
        ComposerModelChip(
            label = label,
            effortLabel = effortLabel,
            enabled = enabled,
            onClick = onClick,
        )
    }
}
