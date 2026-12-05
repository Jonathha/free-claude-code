package com.example.fcc.ui.components

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerBasicTextField(
    draft: String,
    onDraftChange: (String) -> Unit,
    canSend: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onNeedsExpandedSpace: (Boolean) -> Unit = {},
    editFocusKey: String? = null,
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
    // O campo guarda o próprio cursor e a composição do teclado (IME). Assim a digitação não
    // "pula" nem perde letras. Se o texto mudar por fora (ditado por voz, limpar após enviar),
    // mostramos o novo texto com o cursor no fim.
    var internalValue by remember {
        mutableStateOf(TextFieldValue(text = draft, selection = TextRange(draft.length)))
    }
    // A largura compacta do campo é 78 dp menor que o texto medido;
    // detecta também linhas únicas cujo final seria ocultado pelo corte.
    val compactReservedWidthPx = with(LocalDensity.current) { 78.dp.toPx() }
    val fieldValue = if (internalValue.text == draft) {
        internalValue
    } else {
        TextFieldValue(text = draft, selection = TextRange(draft.length))
    }
    BasicTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            val textChanged = newValue.text != fieldValue.text
            internalValue = newValue
            if (textChanged) onDraftChange(newValue.text)
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textStrong),
        cursorBrush = SolidColor(colors.orange),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(
            onSend = { if (canSend && !isStreaming) onSend() }
        ),
        onTextLayout = { result ->
            val clippedSingleLine = result.lineCount > 0 &&
                result.getLineRight(0) > result.size.width - compactReservedWidthPx
            onNeedsExpandedSpace(result.lineCount > 1 || clippedSingleLine)
        },
        maxLines = 9,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .testTag("chat_composer_input"),
    )
}
