package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.delay

@Composable
fun NamedCodeBlockCard(
    block: MarkdownBlock.CodeBlock,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(block.code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = modifier
            .fillMaxWidth()
            .testTag("code_block_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CodeBlockHeader(
                block = block,
                colors = colors,
                copied = copied,
                onCopy = {
                    clipboard.setText(AnnotatedString(block.code))
                    copied = true
                },
            )
            HorizontalDivider(color = colors.line)
            CodeBlockBody(block = block, colors = colors)
        }
    }
}
