package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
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
    onFocusChanged: (Boolean) -> Unit,
) {
    // A rolagem de textos longos fica por conta do próprio campo (maxLines), que mantém o
    // cursor sempre visível enquanto se digita ou dita.
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = minHeight, max = 152.dp)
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
            onFocusChanged = onFocusChanged,
        )
    }
}
