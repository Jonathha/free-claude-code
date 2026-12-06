package com.example.fcc.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.LineHeightStyle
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
            val code = block.code.ifEmpty { if (block.isOpenStream) " " else "" }
            val chunks = remember(code) { code.split('\n').chunked(32).map { it.joinToString("\n") } }
            Column {
                chunks.forEachIndexed { index, chunk ->
                    val trim = when {
                        chunks.size == 1 -> null
                        index == 0 -> LineHeightStyle.Trim.FirstLineTop
                        index == chunks.lastIndex -> LineHeightStyle.Trim.LastLineBottom
                        else -> LineHeightStyle.Trim.None
                    }
                    CodeBlockText(chunk, colors, trim)
                }
            }
        }
    }
}

@Composable
private fun CodeBlockText(
    code: String,
    colors: FccSemanticColors,
    trim: LineHeightStyle.Trim?,
) {
    Text(
        text = code,
        style = if (trim == null) MonoTextStyle else MonoTextStyle.copy(
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Proportional,
                trim = trim,
            ),
        ),
        color = colors.textStrong.copy(alpha = 0.94f),
        softWrap = false,
    )
}
