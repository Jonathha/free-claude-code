package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun RowScope.ComposerTextField(
    draft: String,
    onDraftChange: (String) -> Unit,
    isVoiceListening: Boolean,
    canSend: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
    minHeight: Dp = 48.dp,
) {
    val textScrollState = rememberScrollState()
    LaunchedEffect(draft.isEmpty()) {
        if (draft.isEmpty() && textScrollState.value != 0) {
            textScrollState.scrollTo(0)
        }
    }
    LaunchedEffect(draft.length, isVoiceListening) {
        if (isVoiceListening && textScrollState.maxValue > 0) {
            textScrollState.animateScrollTo(textScrollState.maxValue)
        }
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = minHeight, max = 152.dp)
            .verticalScroll(textScrollState)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (draft.isEmpty()) {
            ComposerPlaceholder(isVoiceListening = isVoiceListening)
        }
        ComposerBasicTextField(
            draft = draft,
            onDraftChange = onDraftChange,
            canSend = canSend,
            isStreaming = isStreaming,
            onSend = onSend,
        )
    }
}
