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
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.withContext

@Composable
internal fun ColumnScope.ChatScreenMessageList(
    messages: List<ChatUiMessage>,
    listState: LazyListState,
    speechController: ChatSpeechController,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
    bottomOverlayHeightPx: () -> Int,
    onSelectText: (String) -> Unit = {},
    onEditMessage: ((String) -> Unit)? = null,
) {
    // Parse finished answers off the main thread so scrolling them back into view is only cache lookups.
    // Keyed on what changes when answers finish or the conversation switches, not on every streamed token.
    val colors = LocalFccColors.current
    LaunchedEffect(
        messages.size,
        messages.firstOrNull()?.id,
        messages.lastOrNull()?.isStreaming,
        colors.panelStrong,
        colors.textStrong,
    ) {
        val snapshot = messages
        withContext(Dispatchers.Default) {
            // Newest first: those are the ones on screen right after opening a conversation.
            var warmed = 0
            for (msg in snapshot.asReversed()) {
                ensureActive()
                if (msg.role == "user" || msg.isStreaming || msg.isError) continue
                if (warmed++ >= 12) break
                buildAssistantTimeline(msg.text, msg.agentSteps).forEach { item ->
                    ensureActive()
                    if (item is AssistantTimelineItem.Text) {
                        prewarmChatMarkdown(item.text, colors.panelStrong, colors.textStrong)
                    }
                }
            }
        }
    }
    val recentPrompts = remember(listState, messages.firstOrNull()?.id) { RecentPromptItems() }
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
                    recentPrompts.RetainItem(msg.id)
                    UserChatBubble(
                        message = msg,
                        onSelectText = onSelectText,
                        onEdit = onEditMessage?.let { edit -> { edit(msg.id) } },
                    )
                } else {
                    AssistantChatBubble(
                        message = msg,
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
