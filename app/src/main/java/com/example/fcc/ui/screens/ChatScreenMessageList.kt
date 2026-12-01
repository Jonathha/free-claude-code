package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ConnectInitialTarget

@Composable
internal fun ChatScreenMessageList(
    messages: List<ChatUiMessage>,
    listState: LazyListState,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenSummary: (String) -> Unit,
    onOpenPreview: (PreviewArtifactRecord) -> Unit,
) {
      Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(colors.panelStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Text(
                        text = "Como posso ajudar?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textStrong,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = CircleShape,
                        color = colors.panel,
                        border = BorderStroke(1.dp, colors.lineStrong),
                        modifier = Modifier
                            .clickable(onClick = onOpenModelPicker)
                            .testTag("chat_empty_model_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = formatModelFriendly(config.model),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Trocar modelo",
                                tint = colors.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (!hasAnyAccount) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.panel,
                            border = BorderStroke(1.dp, colors.lineStrong),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "Conecte sua conta para começar",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textStrong,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Escolha ChatGPT ou Gemini no nosso proxy web.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onOpenConnect(ConnectInitialTarget.CHATGPT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("empty_connect_chatgpt"),
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ChatGPT", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onOpenConnect(ConnectInitialTarget.GEMINI) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("empty_connect_gemini"),
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gemini", maxLines = 1)
                                    }
                                }
                                TextButton(onClick = onOpenAdvancedProviders) {
                                    Text("Outros provedores (Groq, NVIDIA NIM, OpenRouter)")
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            STARTER_PROMPTS.forEach { suggestion ->
                                Surface(
                                    onClick = {
                                        shouldAutoScroll = true
                                        onSendMessage(suggestion)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.panel,
                                    border = BorderStroke(1.dp, colors.lineStrong),
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textStrong,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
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
                                onOpenSummary = { summaryTargetMessageId = msg.id },
                                onOpenPreview = onOpenPreview,
                            )
                        }
                    }
                }
            }
        }

}
