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
    val streaming = LocalMarkdownStreaming.current
    val chunker = remember { CodeBlockChunks() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        SelectionContainer {
            val code = block.code.ifEmpty { if (block.isOpenStream) " " else "" }
            val chunks = remember(code, streaming, block.isOpenStream) {
                if (streaming || block.isOpenStream) chunker.update(code)
                else cachedFinishedCodeChunks(code)
            }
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


private val finishedCodeChunks = LruMemo<String, List<String>>(maxEntries = 24)

internal fun cachedFinishedCodeChunks(code: String): List<String> =
    if (code.length > 128_000) CodeBlockChunks().update(code)
    else finishedCodeChunks.getOrPut(code) { CodeBlockChunks().update(code) }

private class CodeBlockChunks {
    private var previous = ""
    private var tailStart = 0
    private var tailLineCount = 0
    private var chunks = listOf("")

    fun update(code: String): List<String> {
        if (code == previous) return chunks
        val grows = code.startsWith(previous)
        val next = if (grows) chunks.dropLast(1).toMutableList() else mutableListOf()
        var start = if (grows) tailStart else 0
        var lineCount = if (grows) tailLineCount else 0
        var newline = code.indexOf('\n', if (grows) previous.length else 0)
        while (newline >= 0) {
            if (++lineCount == 32) {
                next.add(code.substring(start, newline))
                start = newline + 1
                lineCount = 0
            }
            newline = code.indexOf('\n', newline + 1)
        }
        next.add(code.substring(start))
        previous = code
        tailStart = start
        tailLineCount = lineCount
        chunks = next
        return next
    }
}
