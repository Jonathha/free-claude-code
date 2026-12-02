package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EditorialBodyStyle
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownHeadingBlock(level: Int, text: String, colors: FccSemanticColors) {
    val headingStyle = when (level) {
        1 -> EditorialBodyStyle.copy(
            fontSize = 20.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
        )
        2 -> EditorialBodyStyle.copy(
            fontSize = 18.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.SemiBold,
        )
        else -> EditorialBodyStyle.copy(
            fontSize = 16.5.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    val styled = remember(text, colors.panelStrong, colors.textStrong) {
        buildInlineMarkdownString(text, colors.panelStrong, colors.textStrong)
    }
    SelectionContainer {
        Text(
            text = styled,
            style = headingStyle,
            color = colors.textStrong,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}
