package com.example.fcc.ui.components

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerBasicTextField(
    draft: String,
    onDraftChange: (String) -> Unit,
    canSend: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
) {
    val colors = LocalFccColors.current
    BasicTextField(
        value = draft,
        onValueChange = onDraftChange,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textStrong),
        cursorBrush = SolidColor(colors.orange),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(
            onSend = { if (canSend && !isStreaming) onSend() }
        ),
        modifier = Modifier.fillMaxWidth().testTag("chat_composer_input"),
    )
}
