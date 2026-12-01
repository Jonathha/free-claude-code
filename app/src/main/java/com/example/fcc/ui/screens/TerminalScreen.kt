package com.example.fcc.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.fcc.terminal.TerminalLineKind
import com.example.fcc.terminal.TerminalSession
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

@Composable
fun TerminalScreen(
    sessions: List<TerminalSession>,
    activeSessionId: String,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onCloseSession: (String) -> Unit,
    onClearSession: () -> Unit,
    onSubmitCommand: (String) -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    val active = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
    var inputText by remember(active?.id) { mutableStateOf("") }
    var historyCursor by remember(active?.id) { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()

    // Pressing Back in an agent REPL only exits the REPL cleanly — never exits app or stops server.
    BackHandler(enabled = active?.activeAgent != null) {
        onSubmitCommand("/exit")
    }

    LaunchedEffect(active?.lines?.size) {
        val count = active?.lines?.size ?: 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("terminal_screen"),
    ) {
        // Session Tabs Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            sessions.forEach { session ->
                val isCurrent = session.id == active?.id
                FilterChip(
                    selected = isCurrent,
                    onClick = { onSelectSession(session.id) },
                    label = {
                        val suffix = session.activeAgent?.let { " (${it.command})" }.orEmpty()
                        Text("${session.title}$suffix")
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { onCloseSession(session.id) },
                            modifier = Modifier.size(20.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar aba", modifier = Modifier.size(14.dp))
                        }
                    },
                )
            }
            IconButton(
                onClick = onNewSession,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("terminal_new_tab_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nova sessão do terminal")
            }
            IconButton(
                onClick = {
                    val full = active?.lines?.joinToString("\n") { it.text }.orEmpty()
                    clipboard.setText(AnnotatedString(full))
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copiar saída do terminal")
            }
            IconButton(
                onClick = onClearSession,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Limpar terminal")
            }
        }

        // Output Buffer (selectable for copy/paste)
        SelectionContainer(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(active?.lines.orEmpty(), key = { it.id }) { line ->
                    val color = when (line.kind) {
                        TerminalLineKind.COMMAND -> colors.accent
                        TerminalLineKind.INFO -> colors.info
                        TerminalLineKind.ERROR -> colors.error
                        TerminalLineKind.AGENT -> colors.textStrong
                        TerminalLineKind.OUTPUT -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = line.text,
                        style = MonoTextStyle,
                        color = color,
                    )
                }
            }
        }

        if (active?.isBusy == true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Aguardando resposta...", style = MonoTextStyle, color = colors.muted)
            }
        }

        // Termux-style Extra Keys & Quick Launchers Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panelStrong)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val quickButtons = listOf(
                "↑" to {
                    val hist = active?.history.orEmpty()
                    if (hist.isNotEmpty()) {
                        val nextIdx = if (historyCursor < 0) hist.lastIndex else (historyCursor - 1).coerceAtLeast(0)
                        historyCursor = nextIdx
                        inputText = hist[nextIdx]
                    }
                },
                "↓" to {
                    val hist = active?.history.orEmpty()
                    if (historyCursor >= 0 && historyCursor < hist.lastIndex) {
                        historyCursor++
                        inputText = hist[historyCursor]
                    } else {
                        historyCursor = -1
                        inputText = ""
                    }
                },
                "fcc-claude" to { onSubmitCommand("fcc-claude") },
                "fcc-codex" to { onSubmitCommand("fcc-codex") },
                "fcc-opencode" to { onSubmitCommand("fcc-opencode") },
                "fcc-doctor" to { onSubmitCommand("fcc-doctor") },
                "fcc-server" to { onSubmitCommand("fcc-server status") },
                "/model" to { inputText = "/model " },
                "/effort" to { inputText = "/effort " },
                "/status" to { onSubmitCommand("/status") },
                "/exit" to { onSubmitCommand("/exit") },
                "shizuku id" to { onSubmitCommand("shizuku id") },
            )
            quickButtons.forEach { (label, action) ->
                Surface(
                    onClick = action,
                    shape = RoundedCornerShape(8.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.lineStrong),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Text(
                        text = label,
                        style = MonoTextStyle,
                        color = colors.textStrong,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Prompt Input Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panel)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = {
                    val clip = clipboard.getText()?.text
                    if (!clip.isNullOrEmpty()) inputText += clip
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = "Colar")
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (active?.activeAgent != null) "[${active.activeAgent.command}] Pergunte ou use /model..."
                        else "$ fcc-claude, fcc-doctor, shizuku..."
                    )
                },
                textStyle = MonoTextStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank()) {
                            onSubmitCommand(inputText)
                            inputText = ""
                            historyCursor = -1
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_command_input"),
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSubmitCommand(inputText)
                        inputText = ""
                        historyCursor = -1
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("terminal_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Executar comando", tint = colors.accent)
            }
        }
    }
}
