package com.example.fcc.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.flow.collect

@Composable
internal fun rememberComposerEditor(
    draft: String,
    editFocusKey: String?,
    onDraftChange: (String) -> Unit,
): Pair<TextFieldState, () -> Unit> {
    val editor = remember(editFocusKey) { TextFieldState(draft, TextRange(draft.length)) }
    val sync = remember(editor) { ComposerDraftSync(draft) }
    val latestOnChange = rememberUpdatedState(onDraftChange)
    SideEffect {
        if (sync.acceptExternal(draft) && editor.text.toString() != draft) {
            editor.setTextAndPlaceCursorAtEnd(draft)
        }
    }
    LaunchedEffect(editor) {
        snapshotFlow { editor.text.toString() }.collect { text ->
            if (text == editor.text.toString()) sync.publish(text, latestOnChange.value)
        }
    }
    val publish = remember(editor, sync) {
        { sync.publish(editor.text.toString(), latestOnChange.value) }
    }
    return editor to publish
}
