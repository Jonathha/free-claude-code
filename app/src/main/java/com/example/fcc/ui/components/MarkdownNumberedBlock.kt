package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AssistantBodyStyle
import com.example.ui.theme.FccSemanticColors
import com.example.ui.theme.FccDarkText
import com.example.ui.theme.FccLightText

@Composable
internal fun MarkdownNumberedBlock(items: List<Pair<Int, String>>, colors: FccSemanticColors) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { (num, item) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                DisableSelection {
                    Text(
                        text = "$num.",
                        style = AssistantBodyStyle,
                        color = colors.textStrong,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    MarkdownWithSources(item) { text ->
                        val styled = rememberInlineMarkdown(text, colors.panelStrong, colors.textStrong)
                        Text(
                            text = styled,
                            style = AssistantBodyStyle,
                            color = if (colors.isDark) FccDarkText else FccLightText,
                        )
                    }
                }
            }
        }
    }
}
