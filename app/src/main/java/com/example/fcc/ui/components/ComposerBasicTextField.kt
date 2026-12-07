package com.example.fcc.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerBasicTextField(
    editor: TextFieldState,
    onFocusChanged: (Boolean) -> Unit,
    onNeedsExpandedSpace: (Boolean) -> Unit = {},
    editFocusKey: String? = null,
    scrollState: ScrollState = remember(editor) { ScrollState(0) },
) {
    val colors = LocalFccColors.current
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editFocusKey) {
        if (editFocusKey != null) {
            requester.requestFocus()
            keyboard?.show()
        }
    }
    // A largura compacta reserva o espaço dos controles.
    val compactReservedWidthPx = with(LocalDensity.current) { 78.dp.toPx() }
    BasicTextField(
        state = editor,
        scrollState = scrollState,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textStrong),
        cursorBrush = SolidColor(colors.orange),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default,
        ),
        onTextLayout = { getResult ->
            getResult()?.let { result ->
                val clippedSingleLine = result.lineCount > 0 &&
                    result.getLineRight(0) > result.size.width - compactReservedWidthPx
                onNeedsExpandedSpace(result.lineCount > 1 || clippedSingleLine)
            }
        },
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 9),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .testTag("chat_composer_input"),
    )
}
