package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.fcc.messaging.BotRuntimeState
import com.example.fcc.model.FccConfig
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.ui.components.FccSectionCard
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessagingScreen(
    config: FccConfig,
    botState: BotRuntimeState,
    onSaveMessaging: (
        platform: MessagingPlatform,
        telegramToken: String,
        allowedTelegramUserId: String,
        telegramProxyUrl: String,
        discordToken: String,
        allowedDiscordChannels: String,
        rateLimit: Int,
        rateWindow: Double,
        voiceEnabled: Boolean,
        whisperDevice: String,
        whisperModel: String,
    ) -> Unit,
    onStartBot: () -> Unit,
    onStopBot: () -> Unit,
) {
    val colors = LocalFccColors.current
    var platform by remember(config.messagingPlatform) { mutableStateOf(config.messagingPlatform) }
    var telegramToken by remember(config.telegramBotToken) { mutableStateOf(config.telegramBotToken) }
    var allowedTgUser by remember(config.allowedTelegramUserId) { mutableStateOf(config.allowedTelegramUserId) }
    var tgProxy by remember(config.telegramProxyUrl) { mutableStateOf(config.telegramProxyUrl) }
    var discordToken by remember(config.discordBotToken) { mutableStateOf(config.discordBotToken) }
    var allowedDcChannels by remember(config.allowedDiscordChannels) { mutableStateOf(config.allowedDiscordChannels) }
    var rateLimitStr by remember(config.messagingRateLimit) { mutableStateOf(config.messagingRateLimit.toString()) }
    var rateWindowStr by remember(config.messagingRateWindow) { mutableStateOf(config.messagingRateWindow.toString()) }
    var voiceEnabled by remember(config.voiceNoteEnabled) { mutableStateOf(config.voiceNoteEnabled) }
    var whisperDevice by remember(config.whisperDevice) { mutableStateOf(config.whisperDevice) }
    var whisperModel by remember(config.whisperModel) { mutableStateOf(config.whisperModel) }
    var revealTokens by remember { mutableStateOf(false) }

    val (pillLabel, pillTone) = when (botState) {
        is BotRuntimeState.Running -> "Ativo (${botState.platform.label})" to StatusTone.SUCCESS
        is BotRuntimeState.Error -> "Erro: ${botState.message}" to StatusTone.ERROR
        BotRuntimeState.Stopped -> "Parado" to StatusTone.NEUTRAL
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("messaging_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FccSectionCard(
                title = "Plataforma de Mensagens",
                subtitle = "Execute seu bot do Telegram ou Discord direto no celular",
                trailing = { StatusPill(label = pillLabel, tone = pillTone) },
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MessagingPlatform.entries.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("messaging_platform_${p.wireValue}"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onSaveMessaging(
                                platform, telegramToken, allowedTgUser, tgProxy,
                                discordToken, allowedDcChannels,
                                rateLimitStr.toIntOrNull() ?: config.messagingRateLimit,
                                rateWindowStr.toDoubleOrNull() ?: config.messagingRateWindow,
                                voiceEnabled, whisperDevice, whisperModel,
                            )
                            onStartBot()
                        },
                        enabled = platform != MessagingPlatform.NONE,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("start_bot_button"),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Iniciar Bot")
                    }
                    OutlinedButton(
                        onClick = onStopBot,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("stop_bot_button"),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Parar Bot")
                    }
                }
            }
        }

        item {
            FccSectionCard(
                title = "Telegram",
                subtitle = "Long polling com bloqueio opcional por ID de usuário e proxy",
                trailing = {
                    IconButton(onClick = { revealTokens = !revealTokens }) {
                        Icon(
                            if (revealTokens) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Mostrar ou ocultar tokens",
                        )
                    }
                },
            ) {
                OutlinedTextField(
                    value = telegramToken,
                    onValueChange = { telegramToken = it },
                    label = { Text("Token do Bot (TELEGRAM_BOT_TOKEN)") },
                    visualTransformation = if (revealTokens) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_token_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = allowedTgUser,
                    onValueChange = { allowedTgUser = it },
                    label = { Text("ID do Usuário Permitido (recomendado)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = tgProxy,
                    onValueChange = { tgProxy = it },
                    label = { Text("URL de Proxy do Telegram (opcional)") },
                    placeholder = { Text("http://127.0.0.1:7890") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            FccSectionCard(
                title = "Discord",
                subtitle = "Gateway v10 WebSocket e respostas REST",
            ) {
                OutlinedTextField(
                    value = discordToken,
                    onValueChange = { discordToken = it },
                    label = { Text("Token do Bot (DISCORD_BOT_TOKEN)") },
                    visualTransformation = if (revealTokens) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discord_token_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = allowedDcChannels,
                    onValueChange = { allowedDcChannels = it },
                    label = { Text("Canais Permitidos (IDs separados por vírgula)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            FccSectionCard(
                title = "Limites e Notas de Voz",
                subtitle = "Transcrição Whisper via NVIDIA NIM para áudios do Telegram",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateLimitStr,
                        onValueChange = { rateLimitStr = it },
                        label = { Text("Limite") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rateWindowStr,
                        onValueChange = { rateWindowStr = it },
                        label = { Text("Janela (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Transcrição de Áudio", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("VOICE_NOTE_ENABLED", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Switch(checked = voiceEnabled, onCheckedChange = { voiceEnabled = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = whisperDevice,
                        onValueChange = { whisperDevice = it },
                        label = { Text("Provedor Whisper") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = whisperModel,
                        onValueChange = { whisperModel = it },
                        label = { Text("Modelo Whisper") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveMessaging(
                        platform, telegramToken, allowedTgUser, tgProxy,
                        discordToken, allowedDcChannels,
                        rateLimitStr.toIntOrNull() ?: config.messagingRateLimit,
                        rateWindowStr.toDoubleOrNull() ?: config.messagingRateWindow,
                        voiceEnabled, whisperDevice, whisperModel,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("save_messaging_button"),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar Configurações de Mensagens")
            }
        }
    }
}
