package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.theme.EditorialBodyStyle
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownParagraphBlock(text: String, colors: FccSemanticColors) {
    SelectionContainer {
        Text(
            text = buildInlineMarkdownString(
                raw = text,
                codeBg = colors.panelStrong,
                codeFg = colors.textStrong,
            ),
            style = EditorialBodyStyle,
            color = colors.textStrong,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
