package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.ResearchSource
import com.example.fcc.agent.parseResearchCitations
import com.example.ui.theme.FccSemanticColors
import com.example.ui.theme.InterFontFamily

internal data class ResearchCitationPresentation(
    val sources: Map<String, ResearchSource>,
    val onOpen: (List<ResearchSource>) -> Unit,
)

internal val LocalResearchCitations = compositionLocalOf<ResearchCitationPresentation?> { null }

private val slots = Regex("〔FCC:([S0-9a-f,]+)〕")

private data class CitationMeasureKey(
    val site: String, val count: Int, val density: Float, val fontScale: Float,
    val layoutDirection: LayoutDirection,
)
private val citationMeasureMemo = LruMemo<CitationMeasureKey, Placeholder>(maxEntries = 512)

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
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val measurer = rememberTextMeasurer()
    val siteStyle = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 14.sp)
    val countStyle = siteStyle.copy(fontSize = 10.sp)
    val sizes = remember(model.second, density, measurer, siteStyle, countStyle, layoutDirection) {
        model.second.mapValues { (_, group) ->
            val key = CitationMeasureKey(group.first().siteName, group.size,
                density.density, density.fontScale, layoutDirection)
            citationMeasureMemo.getOrPut(key) {
                val site = measurer.measure(AnnotatedString(group.first().siteName), siteStyle,
                    maxLines = 1, softWrap = false).size
                val count = if (group.size > 1) measurer.measure(AnnotatedString("+${group.size - 1}"),
                    countStyle, maxLines = 1, softWrap = false).size else null
                with(density) {
                    // Outer margin (6), inner padding (12), icon (13), gaps (4 each).
                    val fixed = (35 + if (count != null) 4 else 0).dp
                    val width = (fixed + site.width.toDp() + (count?.width ?: 0).toDp())
                        .coerceIn(54.dp, 164.dp)
                    val height = maxOf(13.dp, site.height.toDp(), (count?.height ?: 0).toDp()) + 10.dp
                    Placeholder(width.toSp(), height.toSp(), PlaceholderVerticalAlign.TextCenter)
                }
            }
        }
    }
    val content = model.second.mapValues { (key, group) ->
        val first = group.first()
        InlineTextContent(sizes.getValue(key)) {
            DisableSelection {
                Surface(
                    onClick = { presentation?.onOpen?.invoke(group) },
                    shape = CircleShape,
                    color = colors.panel,
                    border = BorderStroke(1.dp, colors.lineStrong),
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        .testTag("response_inline_citation"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChatSourceIcon(first.iconHost(), modifier = Modifier.size(13.dp))
                        Text(first.siteName, modifier = Modifier.weight(1f), color = colors.textStrong,
                            style = siteStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (group.size > 1) Text("+${group.size - 1}", color = colors.muted, style = countStyle, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
    Text(text = model.first, style = style, color = color, modifier = modifier, inlineContent = content)
}

// Untrusted Markdown can place a marker inside a code fence; never hand it to the code renderer.
internal fun String.withoutResearchCitations(): String = parseResearchCitations(this).text
