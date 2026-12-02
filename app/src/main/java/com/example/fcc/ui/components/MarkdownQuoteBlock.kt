package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EditorialBodyStyle
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownQuoteBlock(text: String, colors: FccSemanticColors) {
    val styled = remember(text, colors.panelStrong, colors.textStrong) {
        buildInlineMarkdownString(text, colors.panelStrong, colors.textStrong)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(colors.lineStrong),
        )
        Spacer(modifier = Modifier.width(12.dp))
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                text = styled,
                style = EditorialBodyStyle.copy(fontStyle = FontStyle.Italic),
                color = colors.textStrong.copy(alpha = 0.88f),
            )
        }
    }
}
