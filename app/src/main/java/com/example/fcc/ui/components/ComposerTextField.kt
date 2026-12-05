package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposerTextField(
    draft: String,
    onDraftChange: (String) -> Unit,
    isVoiceListening: Boolean,
    canSend: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
    minHeight: Dp = 48.dp,
    topPadding: Dp = 4.dp,
    onFocusChanged: (Boolean) -> Unit,
    onNeedsExpandedSpace: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    editFocusKey: String? = null,
) {
    // A rolagem de textos longos fica por conta do próprio campo (maxLines), que mantém o
    // cursor sempre visível enquanto se digita ou dita.
    Box(
        modifier = modifier
            .heightIn(min = minHeight, max = 236.dp)
            .padding(start = 4.dp, end = 4.dp, top = topPadding, bottom = 4.dp),
        contentAlignment = contentAlignment,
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
            onFocusChanged = onFocusChanged,
            onNeedsExpandedSpace = onNeedsExpandedSpace,
            editFocusKey = editFocusKey,
        )
    }
}
