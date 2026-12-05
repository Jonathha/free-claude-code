package com.example.fcc.ui.components

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerBasicTextField(
    draft: String,
    onDraftChange: (String) -> Unit,
    canSend: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onWrappedLinesChanged: (Boolean) -> Unit = {},
) {
    val colors = LocalFccColors.current
    // O campo guarda o próprio cursor e a composição do teclado (IME). Assim a digitação não
    // "pula" nem perde letras. Se o texto mudar por fora (ditado por voz, limpar após enviar),
    // mostramos o novo texto com o cursor no fim.
    var internalValue by remember { mutableStateOf(TextFieldValue(draft)) }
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
        onTextLayout = { result -> onWrappedLinesChanged(result.lineCount > 1) },
        maxLines = 9,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .testTag("chat_composer_input"),
    )
}
