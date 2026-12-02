package com.example.fcc.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FccSemanticColors
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun CodeBlockBody(block: MarkdownBlock.CodeBlock, colors: FccSemanticColors) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        SelectionContainer {
            Text(
                text = block.code.ifEmpty { if (block.isOpenStream) " " else "" },
                style = MonoTextStyle,
                color = colors.textStrong.copy(alpha = 0.94f),
                softWrap = false,
            )
        }
    }
}
