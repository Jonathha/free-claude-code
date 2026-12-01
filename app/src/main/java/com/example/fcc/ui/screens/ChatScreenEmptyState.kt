package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.ChatScreenEmptyState(
    config: FccConfig,
    hasAnyAccount: Boolean,
    onOpenModelPicker: () -> Unit,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onStarterPromptClick: (String) -> Unit,
) {
    val colors = LocalFccColors.current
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
                                        onStarterPromptClick(suggestion)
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
}
