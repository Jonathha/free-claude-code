package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AssistantBodyStyle
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownQuoteBlock(text: String, colors: FccSemanticColors) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .researchQuoteRail(colors.lineStrong),
        )
        ResearchCitationText(
            raw = text,
            colors = colors,
            style = AssistantBodyStyle.copy(fontStyle = FontStyle.Italic),
            color = colors.textStrong.copy(alpha = 0.88f),
            modifier = Modifier.fillMaxWidth().padding(start = 15.dp),
        )
    }
}

private fun Modifier.researchQuoteRail(color: Color) = drawBehind {
    drawRoundRect(color, size = Size(3.dp.toPx(), size.height), cornerRadius = CornerRadius(2.dp.toPx()))
}
