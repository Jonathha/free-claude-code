package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget

@Composable
internal fun ColumnScope.ChatScreenMessageList(
    messages: List<ChatUiMessage>,
    listState: LazyListState,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
    bottomInset: Dp = 0.dp,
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
                    bottom = 14.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(
                    items = messages,
                    key = { it.id },
                    contentType = { it.role },
                ) { msg ->
                    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        if (msg.role == "user") {
                            UserChatBubble(message = msg)
                        } else {
                            AssistantChatBubble(
                                message = msg,
                                onConnectAccount = { onOpenConnect(ConnectInitialTarget.CHOOSE) },
                                onOpenSummary = { onOpenSummary(msg.id) },
                                onOpenPreview = onOpenPreview,
                            )
                        }
                    }
                }
            }
}
