package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.ui.components.prewarmChatMarkdown
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.yield
import kotlinx.coroutines.withContext

@Composable
internal fun ColumnScope.ChatScreenMessageList(
    messages: List<ChatUiMessage>,
    conversationId: String?,
    listState: LazyListState,
    speechController: ChatSpeechController,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
    bottomOverlayHeightPx: () -> Int,
    onSelectText: (String) -> Unit = {},
    onEditMessage: ((String) -> Unit)? = null,
) {
    // Warm nearby finished messages off the UI thread, not just the newest answers.
    val colors = LocalFccColors.current
    val latestMessages = rememberUpdatedState(messages)
    LaunchedEffect(
        listState,
        messages.size,
        messages.firstOrNull()?.id,
        messages.lastOrNull()?.id,
        messages.lastOrNull()?.isStreaming,
        colors.panelStrong,
        colors.textStrong,
    ) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull()?.index
            val last = visible.lastOrNull()?.index
            if (first != null && last != null) first..last else null
        }.filterNotNull().conflate().collect { visible ->
            val snapshot = latestMessages.value
            withContext(Dispatchers.Default) {
                for (index in chatWarmupIndices(snapshot.size, visible.first, visible.last)) {
                    ensureActive()
                    val msg = snapshot[index]
                    if (msg.role == "user" || msg.isStreaming || msg.isError) continue
                    cachedAssistantTimeline(msg.text, msg.agentSteps, msg.researchCitations).forEach { item ->
                        ensureActive()
                        if (item is AssistantTimelineItem.Text) {
                            prewarmChatMarkdown(item.text, colors.panelStrong, colors.textStrong)
                        }
                    }
                    yield()
                }
            }
        }
    }
    val firstId = messages.firstOrNull()?.id
    val lastUserId = messages.lastOrNull { it.role == "user" }?.id
    // Reposiciona somente ao abrir a conversa ou enviar outra mensagem, nunca por token.
    LaunchedEffect(firstId, lastUserId) {
        val target = messages.indexOfLast { it.role == "user" }
        if (target >= 0) listState.scrollToItem(target)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 18.dp,
            top = 14.dp,
            end = 18.dp,
            bottom = 14.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(
            items = messages,
            key = { it.id },
            contentType = { it.role },
        ) { msg ->
            Box(
                modifier = Modifier
                    // Newly added messages fade in; existing ones never move or animate on scroll.
                    .animateItem(fadeInSpec = tween(220), placementSpec = null, fadeOutSpec = null)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                if (msg.role == "user") {
                    UserChatBubble(
                        message = msg,
                        onSelectText = onSelectText,
                        onEdit = onEditMessage?.let { edit -> { edit(msg.id) } },
                    )
                } else {
                    AssistantChatBubble(
                        message = msg,
                        deepSeekScope = if (msg.isError) messages.asReversed().asSequence().dropWhile { it.id != msg.id }
                            .firstOrNull { it.editScope != null }?.editScope ?: conversationId else null,
                        isSpeaking = speechController.speakingMessageId == msg.id,
                        onToggleSpeech = { speechController.toggle(msg.id, msg.text) },
                        onConnectAccount = { onOpenConnect(ConnectInitialTarget.CHOOSE) },
                        onOpenSummary = { onOpenSummary(msg.id) },
                        onOpenPreview = onOpenPreview,
                        onSelectText = { onSelectText(msg.text) },
                    )
                }
            }
        }
        item(key = "tail_spacer", contentType = "tail_spacer") {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { _, constraints ->
                        val h = bottomOverlayHeightPx().coerceAtLeast(0) + 12.dp.roundToPx()
                        layout(constraints.maxWidth, h) {}
                    },
            )
        }
    }
}
