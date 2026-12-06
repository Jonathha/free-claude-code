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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.ui.components.prewarmChatMarkdown
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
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
    // Ao enviar, a mensagem do usuário fica fixa no topo e a resposta cresce para baixo, sem a tela se mover sozinha.
    val viewportPx = remember { mutableIntStateOf(0) }
    val itemHeights = remember { mutableStateMapOf<String, Int>() }
    val firstId = messages.firstOrNull()?.id
    val lastUserId = messages.lastOrNull { it.role == "user" }?.id
    val keepPinned = remember(listState, firstId, lastUserId) { mutableStateOf(lastUserId != null) }
    val manualScroll = remember(keepPinned) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f && keepPinned.value) {
                    keepPinned.value = false
                }
                return Offset.Zero
            }
        }
    }
    val pinIds = remember(messages.size, firstId, lastUserId) {
        val lastUser = messages.indexOfLast { it.role == "user" }
        if (lastUser < 0) emptyList() else messages.subList(lastUser, messages.size).map { it.id }
    }
    LaunchedEffect(firstId, lastUserId, messages.size) {
        val target = messages.indexOfLast { it.role == "user" }
        if (target < 0 || !keepPinned.value) return@LaunchedEffect
        listState.scrollToItem(target)
        val anchorIndex = listState.firstVisibleItemIndex
        val anchorOffset = listState.firstVisibleItemScrollOffset
        // Com o último turno medido, o espaço final deixa a mensagem encostar no topo.
        snapshotFlow {
            !keepPinned.value || (viewportPx.intValue > 0 && pinIds.all { itemHeights.containsKey(it) })
        }.first { it }
        if (keepPinned.value && !listState.isScrollInProgress &&
            listState.firstVisibleItemIndex == anchorIndex &&
            listState.firstVisibleItemScrollOffset == anchorOffset
        ) {
            listState.scrollToItem(target)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .nestedScroll(manualScroll)
            .onSizeChanged { viewportPx.intValue = it.height },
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
                    .then(
                        if (msg.id in pinIds) Modifier.onSizeChanged { itemHeights[msg.id] = it.height } else Modifier,
                    )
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
                        val overlayHeight = bottomOverlayHeightPx().coerceAtLeast(0)
                        val h = if (keepPinned.value) {
                            val gap = 20.dp.roundToPx()
                            val pad = 14.dp.roundToPx()
                            val used = pinIds.fold(0) { acc, id -> acc + (itemHeights[id] ?: 0) } + pinIds.size * gap
                            (viewportPx.intValue - 2 * pad - used).coerceAtLeast(overlayHeight)
                        } else {
                            overlayHeight
                        }
                        layout(constraints.maxWidth, h) {}
                    },
            )
        }
    }
}
