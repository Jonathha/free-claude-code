package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AssistantBodyStyle
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownHeadingBlock(level: Int, text: String, colors: FccSemanticColors) {
    val headingStyle = when (level) {
        1 -> AssistantBodyStyle.copy(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        2 -> AssistantBodyStyle.copy(
            fontSize = 19.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.SemiBold,
        )
        else -> AssistantBodyStyle.copy(
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    ResearchCitationText(
        raw = text,
        colors = colors,
        style = headingStyle,
        color = colors.textStrong,
        modifier = Modifier.fillMaxWidth(),
    )
}
