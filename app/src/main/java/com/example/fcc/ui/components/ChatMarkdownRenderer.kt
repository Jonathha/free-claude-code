package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EditorialBodyStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay

sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletList(val items: List<String>) : MarkdownBlock
    data class NumberedList(val items: List<Pair<Int, String>>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class CodeBlock(
        val language: String,
        val displayName: String,
        val code: String,
        val isOpenStream: Boolean,
    ) : MarkdownBlock
}

/**
 * Parses markdown into structured blocks cleanly and safely during live token streaming.
 * Supports named fenced blocks such as:
 *   ```kotlin:MainActivity.kt
 *   ```python title="script.py"
 *   ```kotlin
 */
fun parseChatMarkdown(raw: String): List<MarkdownBlock> {
    if (raw.isEmpty()) return emptyList()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code block: ```lang:filename or ```lang title="name" or ```lang
        if (trimmed.startsWith("```")) {
            val info = trimmed.removePrefix("```").trim()
            val (lang, name) = parseCodeFenceHeader(info)
            val codeLines = mutableListOf<String>()
            var closed = false
            i++
            while (i < lines.size) {
                val inner = lines[i]
                if (inner.trim().startsWith("```")) {
                    closed = true
                    i++
                    break
                }
                codeLines += inner
                i++
            }
            blocks += MarkdownBlock.CodeBlock(
                language = lang,
                displayName = name,
                code = codeLines.joinToString("\n"),
                isOpenStream = !closed,
            )
            continue
        }

        // Horizontal rule
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            blocks += MarkdownBlock.Divider
            i++
            continue
        }

        // Heading (#, ##, ###)
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length.coerceIn(1, 3)
            val title = headingMatch.groupValues[2].trim()
            blocks += MarkdownBlock.Heading(level, title)
            i++
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines += lines[i].trim().removePrefix(">").trimStart()
                i++
            }
            blocks += MarkdownBlock.Quote(quoteLines.joinToString("\n"))
            continue
        }

        // Bullet list
        if (BULLET_REGEX.matches(trimmed)) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i].trim()
                val match = BULLET_REGEX.matchEntire(cur) ?: break
                items += match.groupValues[1].trim()
                i++
            }
            blocks += MarkdownBlock.BulletList(items)
            continue
        }

        // Numbered list
        if (NUMBERED_REGEX.matches(trimmed)) {
            val items = mutableListOf<Pair<Int, String>>()
            while (i < lines.size) {
                val cur = lines[i].trim()
                val match = NUMBERED_REGEX.matchEntire(cur) ?: break
                val num = match.groupValues[1].toIntOrNull() ?: (items.size + 1)
                items += (num to match.groupValues[2].trim())
                i++
            }
            blocks += MarkdownBlock.NumberedList(items)
            continue
        }

        // Standard paragraph (absorb consecutive non-structural lines)
        val paraLines = mutableListOf<String>()
        while (i < lines.size) {
            val cur = lines[i]
            val curTrim = cur.trim()
            if (curTrim.isEmpty() ||
                curTrim.startsWith("```") ||
                curTrim == "---" ||
                curTrim == "***" ||
                curTrim.startsWith(">") ||
                HEADING_REGEX.matches(curTrim) ||
                BULLET_REGEX.matches(curTrim) ||
                NUMBERED_REGEX.matches(curTrim)
            ) {
                break
            }
            paraLines += cur
            i++
        }
        if (paraLines.isNotEmpty()) {
            blocks += MarkdownBlock.Paragraph(paraLines.joinToString("\n"))
        }
    }

    return blocks
}

internal fun parseCodeFenceHeader(info: String): Pair<String, String> {
    if (info.isBlank()) return "" to "Código"

    val titleMatch = TITLE_ATTR_REGEX.find(info)
    val explicitTitle = titleMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

    val primaryToken = info.split(' ', '\t').firstOrNull().orEmpty().trim()
    if (primaryToken.contains(':')) {
        val lang = primaryToken.substringBefore(':').trim().lowercase()
        val name = primaryToken.substringAfter(':').trim().ifBlank { explicitTitle ?: friendlyLanguageTitle(lang) }
        return lang to name
    }

    val lang = primaryToken.lowercase()
    val name = explicitTitle ?: friendlyLanguageTitle(lang)
    return lang to name
}

private fun friendlyLanguageTitle(lang: String): String {
    if (lang.isBlank()) return "Código"
    return when (lang.lowercase()) {
        "kt", "kotlin" -> "Código Kotlin"
        "java" -> "Código Java"
        "py", "python" -> "Script Python"
        "js", "javascript" -> "Script JavaScript"
        "ts", "typescript" -> "Código TypeScript"
        "sh", "bash", "zsh" -> "Script Shell"
        "html" -> "Documento HTML"
        "css" -> "Folha de Estilo CSS"
        "json" -> "Dados JSON"
        "xml" -> "Arquivo XML"
        "sql" -> "Consulta SQL"
        else -> "Código ${lang.replaceFirstChar { it.uppercase() }}"
    }
}

@Composable
fun ChatMarkdownContent(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val blocks = remember(text) { parseChatMarkdown(text) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> {
                    SelectionContainer {
                        Text(
                            text = buildInlineMarkdownString(
                                raw = block.text,
                                codeBg = colors.panelStrong,
                                codeFg = colors.textStrong,
                            ),
                            style = EditorialBodyStyle,
                            color = colors.textStrong,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> EditorialBodyStyle.copy(fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold)
                        2 -> EditorialBodyStyle.copy(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
                        else -> EditorialBodyStyle.copy(fontSize = 16.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
                    }
                    SelectionContainer {
                        Text(
                            text = buildInlineMarkdownString(block.text, colors.panelStrong, colors.textStrong),
                            style = headingStyle,
                            color = colors.textStrong,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        )
                    }
                }

                is MarkdownBlock.BulletList -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        block.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "•",
                                    style = EditorialBodyStyle,
                                    color = colors.muted,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                                SelectionContainer(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = buildInlineMarkdownString(item, colors.panelStrong, colors.textStrong),
                                        style = EditorialBodyStyle,
                                        color = colors.textStrong,
                                    )
                                }
                            }
                        }
                    }
                }

                is MarkdownBlock.NumberedList -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        block.items.forEach { (num, item) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "$num.",
                                    style = EditorialBodyStyle,
                                    color = colors.muted,
                                    modifier = Modifier.padding(start = 2.dp),
                                )
                                SelectionContainer(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = buildInlineMarkdownString(item, colors.panelStrong, colors.textStrong),
                                        style = EditorialBodyStyle,
                                        color = colors.textStrong,
                                    )
                                }
                            }
                        }
                    }
                }

                is MarkdownBlock.Quote -> {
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
                                text = buildInlineMarkdownString(block.text, colors.panelStrong, colors.textStrong),
                                style = EditorialBodyStyle.copy(fontStyle = FontStyle.Italic),
                                color = colors.textStrong.copy(alpha = 0.88f),
                            )
                        }
                    }
                }

                is MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = colors.line,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                is MarkdownBlock.CodeBlock -> {
                    NamedCodeBlockCard(block = block)
                }
            }
        }
    }
}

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
            // Header bar with Code Name + Copy button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.panelStrong)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = block.displayName,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = colors.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("code_block_title"),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.panel,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(block.code))
                            copied = true
                        }
                        .testTag("code_block_copy_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = if (copied) "Copiado" else "Copiar código",
                            tint = if (copied) colors.accent else colors.textStrong,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (copied) "Copiado" else "Copiar",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            color = if (copied) colors.accent else colors.textStrong,
                            maxLines = 1,
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.line)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = block.code.ifEmpty { if (block.isOpenStream) " " else "" },
                        style = MonoTextStyle,
                        color = colors.textStrong.copy(alpha = 0.94f),
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun buildInlineMarkdownString(
    raw: String,
    codeBg: Color,
    codeFg: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        when {
            // Inline code `...`
            raw[i] == '`' -> {
                val close = raw.indexOf('`', i + 1)
                if (close > i) {
                    val token = raw.substring(i + 1, close)
                    pushStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.5.sp,
                            background = codeBg,
                            color = codeFg,
                        )
                    )
                    append(" $token ")
                    pop()
                    i = close + 1
                } else {
                    append(raw[i])
                    i++
                }
            }

            // Bold **...**
            raw.startsWith("**", i) -> {
                val close = raw.indexOf("**", i + 2)
                if (close > i + 1) {
                    val inner = raw.substring(i + 2, close)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(inner)
                    pop()
                    i = close + 2
                } else {
                    append("**")
                    i += 2
                }
            }

            // Italic *...* (single asterisk not followed by space)
            raw[i] == '*' && i + 1 < len && raw[i + 1] != ' ' -> {
                val close = raw.indexOf('*', i + 1)
                if (close > i + 1 && raw[close - 1] != ' ') {
                    val inner = raw.substring(i + 1, close)
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(inner)
                    pop()
                    i = close + 1
                } else {
                    append(raw[i])
                    i++
                }
            }

            else -> {
                append(raw[i])
                i++
            }
        }
    }
}

private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
private val BULLET_REGEX = Regex("""^[-*+]\s+(.+)$""")
private val NUMBERED_REGEX = Regex("""^(\d+)\.\s+(.+)$""")
private val TITLE_ATTR_REGEX = Regex("""(?:title|filename|name)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
