package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.theme.AssistantBodyStyle
import com.example.ui.theme.FccSemanticColors
import com.example.ui.theme.FccDarkText
import com.example.ui.theme.FccLightText

@Composable
internal fun MarkdownParagraphBlock(text: String, colors: FccSemanticColors) {
    val styled = rememberInlineMarkdown(text, colors.panelStrong, colors.textStrong)
    Text(
        text = styled,
        style = AssistantBodyStyle,
        color = if (colors.isDark) FccDarkText else FccLightText,
        modifier = Modifier.fillMaxWidth(),
    )
}
