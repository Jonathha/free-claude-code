package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.ResearchSource
import com.example.fcc.agent.parseResearchCitations
import com.example.ui.theme.FccSemanticColors
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal data class ResearchCitationPresentation(
    val sources: Map<String, ResearchSource>,
    val onOpen: (List<ResearchSource>) -> Unit,
)

internal val LocalResearchCitations = compositionLocalOf<ResearchCitationPresentation?> { null }

private val slots = Regex("〔FCC:([S0-9a-f,]+)〕")

@Composable
internal fun ResearchCitationText(
    raw: String,
    colors: FccSemanticColors,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val styled = rememberInlineMarkdown(raw, colors.panelStrong, colors.textStrong)
    val presentation = LocalResearchCitations.current
    if (!raw.contains('〔')) {
        Text(text = styled, style = style, color = color, modifier = modifier)
        return
    }
    val model = remember(styled, presentation?.sources) {
        val entries = linkedMapOf<String, List<ResearchSource>>()
        val annotated = buildAnnotatedString {
            var cursor = 0
            for (match in slots.findAll(styled.text)) {
                append(styled, cursor, match.range.first)
                val sources = match.groupValues[1].split(',').mapNotNull { presentation?.sources?.get(it) }
                    .distinctBy { it.id }
                if (sources.isNotEmpty()) {
                    val key = "citation-${entries.size}"
                    entries[key] = sources
                    // The alternative text is used by accessibility/selection; no internal ID is included.
                    append('\u200B')
                    appendInlineContent(key, "\u200B")
                }
                cursor = match.range.last + 1
            }
            append(styled, cursor, styled.length)
        }
        annotated to entries
    }
    val content = model.second.mapValues { (_, group) ->
        val first = group.first()
        val plus = if (group.size > 1) 22 else 0
        val width = (34 + first.siteName.length.coerceAtMost(15) * 6 + plus).coerceIn(54, 144)
        InlineTextContent(Placeholder(width.sp, 24.sp, PlaceholderVerticalAlign.TextCenter)) {
            DisableSelection {
                Surface(
                    onClick = { presentation?.onOpen?.invoke(group) },
                    shape = CircleShape,
                    color = colors.panel,
                    border = BorderStroke(1.dp, colors.lineStrong),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp)
                        .testTag("response_inline_citation"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChatSourceIcon(first.url.toHttpUrlOrNull()?.host.orEmpty().removePrefix("www."))
                        Text(first.siteName, modifier = Modifier.weight(1f), color = colors.textStrong,
                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (group.size > 1) Text("+${group.size - 1}", color = colors.muted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
    Text(text = model.first, style = style, color = color, modifier = modifier, inlineContent = content)
}

// Untrusted Markdown can place a marker inside a code fence; never hand it to the code renderer.
internal fun String.withoutResearchCitations(): String = parseResearchCitations(this).text
