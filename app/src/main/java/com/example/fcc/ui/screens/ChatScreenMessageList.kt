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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget

@Composable
internal fun ColumnScope.ChatScreenMessageList(
    messages: List<ChatUiMessage>,
    listState: LazyListState,
    speechController: ChatSpeechController,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
    bottomOverlayHeightPx: () -> Int,
    onLastMessageHeightChanged: (Int) -> Unit,
) {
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
            val sizeObserver = if (msg.id == messages.lastOrNull()?.id) {
                Modifier.onSizeChanged { onLastMessageHeightChanged(it.height) }
            } else {
                Modifier
            }
            Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().then(sizeObserver)) {
                if (msg.role == "user") {
                    UserChatBubble(message = msg)
                } else {
                    AssistantChatBubble(
                        message = msg,
                        isSpeaking = speechController.speakingMessageId == msg.id,
                        onToggleSpeech = { speechController.toggle(msg.id, msg.text) },
                        onConnectAccount = { onOpenConnect(ConnectInitialTarget.CHOOSE) },
                        onOpenSummary = { onOpenSummary(msg.id) },
                        onOpenPreview = onOpenPreview,
                    )
                }
            }
        }
        item(key = "bottom_overlay_spacer", contentType = "bottom_spacer") {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { _, constraints ->
                        val h = bottomOverlayHeightPx().coerceAtLeast(0)
                        layout(constraints.maxWidth, h) {}
                    },
            )
        }
    }
}
