package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ThemeMode
import com.example.fcc.proxy.LogLevel
import com.example.fcc.proxy.ProxyLogEntry
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import com.example.fcc.ui.components.FccSectionCard
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServerScreen(
    config: FccConfig,
    serverState: ProxyServerState,
    shizukuStatus: ShizukuStatus,
    logs: List<ProxyLogEntry>,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onClearLogs: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    val adminCode = androidx.compose.runtime.remember(config.port) {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val isRunning = serverState is ProxyServerState.Running
    val (serverLabel, serverTone) = when (serverState) {
        is ProxyServerState.Running -> "Ativo :${serverState.port}" to StatusTone.SUCCESS
        is ProxyServerState.Starting -> "Iniciando..." to StatusTone.INFO
        is ProxyServerState.Error -> "Erro" to StatusTone.ERROR
        ProxyServerState.Stopped -> "Parado" to StatusTone.NEUTRAL
    }

    val shizukuTone = when (shizukuStatus) {
        is ShizukuStatus.Ready -> StatusTone.SUCCESS
        is ShizukuStatus.PermissionRequired -> StatusTone.WARN
        ShizukuStatus.NotRunning -> StatusTone.WARN
        ShizukuStatus.NotInstalled -> StatusTone.ERROR
    }

    val endpointUrl = "http://127.0.0.1:${config.port}"
    val confirming = androidx.compose.runtime.remember(config.port) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    if (confirming.value) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirming.value = false },
            title = { Text("Autorizar painel local") },
            text = { Text("Digite este código apenas no painel em $endpointUrl/admin. Ele vale por 30 minutos.\n\n" +
                adminCode.value.orEmpty().chunked(4).joinToString(" ")) },
            confirmButton = {
                Button(enabled = (serverState as? ProxyServerState.Running)?.port == config.port,
                    onClick = { confirming.value = false; uriHandler.openUri("$endpointUrl/admin") }) {
                    Text("Abrir painel")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirming.value = false; adminCode.value = null
                    com.example.fcc.proxy.AdminAccess.revoke() }) { Text("Cancelar") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("server_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FccSectionCard(
                title = "Servidor Proxy Local",
                subtitle = "Gateway HTTP apenas no localhost • Autenticação ${if (config.proxyAuthEnabled) "ATIVA" else "DESATIVADA"}",
                trailing = { StatusPill(label = serverLabel, tone = serverTone) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(endpointUrl, style = MonoTextStyle, color = colors.textStrong)
                        Text(
                            text = "Modelo: ${config.model}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    IconButton(onClick = { clipboard.setText(AnnotatedString(endpointUrl)) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copiar URL do proxy")
                    }
                }

                if (config.proxyAuthEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Token: ${config.proxyAuthToken}",
                            style = MonoTextStyle,
                            color = colors.muted,
                        )
                        IconButton(onClick = { clipboard.setText(AnnotatedString(config.proxyAuthToken)) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar token")
                        }
                    }
                }

                adminCode.value?.let { code ->
                    Text("Código do painel por 30 minutos • " + code.chunked(4).joinToString(" "),
                        style = MonoTextStyle, color = colors.textStrong)
                }
                if (serverState is ProxyServerState.Error) {
                    Text(
                        text = serverState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = if (isRunning) onStopServer else onStartServer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRunning) colors.error else colors.accent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("toggle_server_button"),
                    ) {
                        Icon(
                            if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isRunning) "Parar Servidor" else "Iniciar Servidor")
                    }
                    OutlinedButton(
                        onClick = onRestartServer,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("restart_server_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reiniciar")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (com.example.BuildConfig.FCC_EMBEDDED_OC) {
                            adminCode.value = com.example.fcc.proxy.AdminAccess.issue(config.port)
                        }
                        if (!isRunning) onStartServer()
                        if (com.example.BuildConfig.FCC_EMBEDDED_OC) confirming.value = true
                        else runCatching { uriHandler.openUri("$endpointUrl/admin") }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_web_admin_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir Painel Web ($endpointUrl/admin)")
                }
            }
        }

        item {
            FccSectionCard(
                title = "Integração Shizuku (Sem Root, uid 2000)",
                subtitle = "Executa comandos shell e mantém o serviço ativo sem root",
                trailing = { StatusPill(label = shizukuStatus.label, tone = shizukuTone) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRequestShizukuPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("request_shizuku_button"),
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Permitir Shizuku")
                    }
                    OutlinedButton(
                        onClick = onOpenShizukuApp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_shizuku_app_button"),
                    ) {
                        Text("Abrir App")
                    }
                    IconButton(
                        onClick = onRefreshShizuku,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Atualizar status do Shizuku")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Se o Shizuku estiver inativo sem root, ative a Depuração Sem Fio ou conecte via ADB e execute:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.input,
                    border = BorderStroke(1.dp, colors.lineStrong),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ShizukuManager.ADB_ACTIVATION_COMMAND,
                            style = MonoTextStyle,
                            color = colors.accent,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(ShizukuManager.ADB_ACTIVATION_COMMAND)) },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar comando ADB")
                        }
                    }
                }
            }
        }

        item {
            FccSectionCard(
                title = "Aparência",
                subtitle = "Escolha entre tema Escuro, Claro ou Sistema",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        item {
            FccSectionCard(
                title = "Logs do Proxy e Shizuku (${logs.size})",
                subtitle = "Chaves de API e tokens são ocultados automaticamente",
                trailing = {
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Limpar logs")
                    }
                },
            ) {
                if (logs.isEmpty()) {
                    Text("Nenhum log registrado ainda.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }

        items(logs.asReversed().take(60), key = { it.id }) { entry ->
            val levelColor = when (entry.level) {
                LogLevel.ERROR -> colors.error
                LogLevel.WARN -> colors.warn
                LogLevel.INFO -> colors.accent
                LogLevel.DEBUG -> colors.muted
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.input, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${entry.timestamp} [${entry.tag}] ${entry.message}",
                    style = MonoTextStyle,
                    color = levelColor,
                )
            }
        }

        item {
            FccSectionCard(
                title = "Licença AGPL-3.0 e Notas do Android",
                subtitle = "Baseado em Jonathha/free-claude-code (fork de Alishahryar1/free-claude-code)",
            ) {
                Text(
                    text = "• Licença: AGPL-3.0-only, Copyright © 2026 Ali Khokhar. Ativos, provedores e endpoints preservados.\n" +
                        "• Motor no Android: Servidor Ktor CIO embarcado em 127.0.0.1:8082.\n" +
                        "• Contas Web suportadas: ChatGPT (OAuth PKCE / Código) e Gemini (Google AI Studio), além de 59 provedores via chave API.\n" +
                        "• Observação: GitHub Copilot Desktop SDK não possui binário para Android ARM64; use ChatGPT, Gemini, OpenRouter, NVIDIA NIM ou Groq.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
        }
    }
}
