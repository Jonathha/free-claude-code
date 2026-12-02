package com.example.fcc.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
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

private val MARKDOWN_SOURCE_LINK = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)""")

internal fun extractChatSourceLinks(markdown: String): List<ChatSourceLink> {
    val seen = linkedSetOf<String>()
    return MARKDOWN_SOURCE_LINK.findAll(markdown).mapNotNull { match ->
        val title = match.groupValues[1].trim()
        val url = match.groupValues[2].trim().trimEnd('.', ',', ';')
        if (title.isBlank() || url.isBlank() || !seen.add(url)) {
            null
        } else {
            val host = runCatching { URI(url).host }
                .getOrNull()
                ?.removePrefix("www.")
                ?.takeIf(String::isNotBlank)
                ?: url
            ChatSourceLink(title = title, url = url, host = host)
        }
    }.toList()
}

internal fun removeSourceMarkdownLinks(markdown: String): String =
    MARKDOWN_SOURCE_LINK.replace(markdown) { it.groupValues[1] }

@Composable
internal fun ChatSourceChips(
    sources: List<ChatSourceLink>,
) {
    if (sources.isEmpty()) return
    val colors = LocalFccColors.current
    var selectedSource by remember(sources) { mutableStateOf<ChatSourceLink?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sources.forEachIndexed { index, source ->
            Surface(
                onClick = { selectedSource = source },
                shape = CircleShape,
                color = colors.panel,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier.testTag("chat_source_chip_$index"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = source.title,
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
