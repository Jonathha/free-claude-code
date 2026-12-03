package com.example.fcc.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFccColors
import java.net.URI

internal data class ChatSourceLink(
    val title: String,
    val url: String,
    val host: String,
)

private val MARKDOWN_SOURCE_LINK = Regex("""(`+)[^\n]*?\1(?!`)|\[([^\]\n]+)]\((https?://[^)\s]+)\)""")
// During streaming, keep the label visible until the closing parenthesis turns it into a chip.
private val STREAMING_LINK = Regex(MARKDOWN_SOURCE_LINK.pattern + """|\[([^\]\n]+)]\(https?://[^)\s]*\z""")

internal fun streamingSourceText(raw: String): String =
    STREAMING_LINK.replace(raw) { match -> match.groups[4]?.value ?: match.value }

private const val SOURCE_LABEL = "Fonte:"

private fun MatchResult.sourceLink(): ChatSourceLink? {
    val title = groupValues[2].trim().removePrefix(SOURCE_LABEL).trim()
    val url = groupValues[3]
    val host = runCatching { URI(url).host }.getOrNull()?.removePrefix("www.")
    if (title.isBlank() || host.isNullOrBlank()) return null
    return ChatSourceLink(title = title, url = url, host = host)
}

internal fun extractChatSourceLinks(markdown: String): List<ChatSourceLink> =
    MARKDOWN_SOURCE_LINK.findAll(markdown).mapNotNull { it.sourceLink() }.distinctBy { it.url }.toList()

internal fun removeSourceMarkdownLinks(markdown: String): String =
    MARKDOWN_SOURCE_LINK.replace(markdown) {
        val label = it.groupValues[2].trim()
        when {
            it.sourceLink() == null -> it.value
            label.startsWith(SOURCE_LABEL) -> ""
            else -> it.groupValues[2]
        }
    }

@Composable
internal fun ChatSourceChips(
    sources: List<ChatSourceLink>,
) {
    if (sources.isEmpty()) return
    val colors = LocalFccColors.current
    var selectedSource by remember { mutableStateOf<ChatSourceLink?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sources.forEachIndexed { index, source ->
            Surface(
                onClick = { selectedSource = source },
                shape = CircleShape,
                color = colors.panel,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier.widthIn(max = 160.dp).testTag("chat_source_chip_$index"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChatSourceIcon(host = source.host)
                    Text(
                        text = source.host,
                        color = colors.textStrong,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    selectedSource?.let { source ->
        ChatSourceBottomSheet(
            source = source,
            onDismiss = { selectedSource = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSourceBottomSheet(
    source: ChatSourceLink,
    onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.panel,
        contentColor = colors.textStrong,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("chat_source_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = source.title,
                color = colors.textStrong,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = source.host,
                    color = colors.muted,
                    fontSize = 13.sp,
                )
            }
            Text(
                text = source.url,
                color = colors.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        uriHandler.openUri(source.url)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowOutward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Abrir fonte")
                }
                TextButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${source.title}\n${source.url}")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar fonte"))
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Compartilhar")
                }
            }
        }
    }
}
