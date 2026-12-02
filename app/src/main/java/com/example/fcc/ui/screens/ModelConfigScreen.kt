package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.ui.components.ClaudeModelPickerDialog
import com.example.fcc.ui.components.FccSectionCard
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelConfigScreen(
    config: FccConfig,
    onQuickSwitchModel: (String, ReasoningPreference) -> Unit,
    onApplyModelConfig: (
        defaultModel: String,
        fableModel: String?,
        opusModel: String?,
        sonnetModel: String?,
        haikuModel: String?,
        reasoningPolicy: ReasoningPreference,
        reasoningFable: ReasoningPreference,
        reasoningOpus: ReasoningPreference,
        reasoningSonnet: ReasoningPreference,
        reasoningHaiku: ReasoningPreference,
        fallbacks: List<ModelFallbackEntry>,
        enableWebTools: Boolean,
        allowPrivateNet: Boolean,
    ) -> Unit,
) {
    val colors = LocalFccColors.current
    var showModelPicker by remember { mutableStateOf(false) }

    var defaultModel by remember(config.model) { mutableStateOf(config.model) }
    var fableModel by remember(config.modelFable) { mutableStateOf(config.modelFable.orEmpty()) }
    var opusModel by remember(config.modelOpus) { mutableStateOf(config.modelOpus.orEmpty()) }
    var sonnetModel by remember(config.modelSonnet) { mutableStateOf(config.modelSonnet.orEmpty()) }
    var haikuModel by remember(config.modelHaiku) { mutableStateOf(config.modelHaiku.orEmpty()) }

    var reasoningPolicy by remember(config.reasoningPolicy) { mutableStateOf(config.reasoningPolicy) }
    var reasoningFable by remember(config.reasoningFable) { mutableStateOf(config.reasoningFable) }
    var reasoningOpus by remember(config.reasoningOpus) { mutableStateOf(config.reasoningOpus) }
    var reasoningSonnet by remember(config.reasoningSonnet) { mutableStateOf(config.reasoningSonnet) }
    var reasoningHaiku by remember(config.reasoningHaiku) { mutableStateOf(config.reasoningHaiku) }

    val fallbacks = remember(config.modelFallbacks) {
        mutableStateListOf<ModelFallbackEntry>().apply { addAll(config.modelFallbacks) }
    }
    var newFallbackModel by remember { mutableStateOf("") }
    var newFallbackKeyNum by remember { mutableStateOf(1) }
    var newFallbackEffort by remember { mutableStateOf(ReasoningPreference.INHERIT) }

    var enableWebTools by remember(config.enableWebServerTools) { mutableStateOf(config.enableWebServerTools) }
    var allowPrivateNet by remember(config.webFetchAllowPrivateNetworks) { mutableStateOf(config.webFetchAllowPrivateNetworks) }

    val availableModels = remember(config) { config.allModelRefs() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("model_config_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FccSectionCard(
                title = "Seletor /model do Claude Code",
                subtitle = "Troque o modelo e o esforço sem reiniciar o proxy",
                trailing = {
                    StatusPill(label = config.reasoningPolicy.label, tone = StatusTone.SUCCESS)
                },
            ) {
                Text(
                    text = config.model,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showModelPicker = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_model_picker_button"),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir Seletor /model")
                }
            }
        }

        item {
            FccSectionCard(
                title = "Modelos e Rotas por Nível",
                subtitle = "Define rotas padrão, fable, opus, sonnet e haiku",
            ) {
                ModelRefInputRow(
                    label = "Padrão (MODEL)",
                    value = defaultModel,
                    onValueChange = { defaultModel = it },
                    suggestions = availableModels,
                    effort = reasoningPolicy,
                    effortOptions = ReasoningPreference.rootOptions,
                    onEffortChange = { reasoningPolicy = it },
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModelRefInputRow(
                    label = "Fable (Opcional)",
                    value = fableModel,
                    onValueChange = { fableModel = it },
                    suggestions = availableModels,
                    effort = reasoningFable,
                    effortOptions = ReasoningPreference.routeOptions,
                    onEffortChange = { reasoningFable = it },
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModelRefInputRow(
                    label = "Opus (Opcional)",
                    value = opusModel,
                    onValueChange = { opusModel = it },
                    suggestions = availableModels,
                    effort = reasoningOpus,
                    effortOptions = ReasoningPreference.routeOptions,
                    onEffortChange = { reasoningOpus = it },
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModelRefInputRow(
                    label = "Sonnet (Opcional)",
                    value = sonnetModel,
                    onValueChange = { sonnetModel = it },
                    suggestions = availableModels,
                    effort = reasoningSonnet,
                    effortOptions = ReasoningPreference.routeOptions,
                    onEffortChange = { reasoningSonnet = it },
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModelRefInputRow(
                    label = "Haiku (Opcional)",
                    value = haikuModel,
                    onValueChange = { haikuModel = it },
                    suggestions = availableModels,
                    effort = reasoningHaiku,
                    effortOptions = ReasoningPreference.routeOptions,
                    onEffortChange = { reasoningHaiku = it },
                )
            }
        }

        item {
            FccSectionCard(
                title = "Modelos de Reserva / Fallback (${fallbacks.size})",
                subtitle = "Tentados em ordem automaticamente em erros 429 / 5xx",
            ) {
                fallbacks.forEachIndexed { idx, entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.lineStrong),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${idx + 1} ${entry.model}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textStrong,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Chave #${entry.apiKeyNumber} • Esforço: ${entry.reasoning.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                            }
                            if (idx > 0) {
                                IconButton(onClick = {
                                    val moved = fallbacks.removeAt(idx)
                                    fallbacks.add(idx - 1, moved)
                                }) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Subir fallback")
                                }
                            }
                            if (idx < fallbacks.lastIndex) {
                                IconButton(onClick = {
                                    val moved = fallbacks.removeAt(idx)
                                    fallbacks.add(idx + 1, moved)
                                }) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Descer fallback")
                                }
                            }
                            IconButton(onClick = { fallbacks.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remover fallback", tint = colors.error)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ModelRefInputRow(
                    label = "Adicionar Fallback (provedor/modelo)",
                    value = newFallbackModel,
                    onValueChange = { newFallbackModel = it },
                    suggestions = availableModels,
                    effort = newFallbackEffort,
                    effortOptions = ReasoningPreference.routeOptions,
                    onEffortChange = { newFallbackEffort = it },
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Chave #:", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        listOf(1, 2, 3, 4).forEach { kNum ->
                            FilterChip(
                                selected = newFallbackKeyNum == kNum,
                                onClick = { newFallbackKeyNum = kNum },
                                label = { Text("#$kNum") },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val clean = newFallbackModel.trim()
                            if (clean.isNotEmpty()) {
                                fallbacks.add(
                                    ModelFallbackEntry(
                                        model = clean,
                                        reasoning = newFallbackEffort,
                                        apiKeyNumber = newFallbackKeyNum,
                                    )
                                )
                                newFallbackModel = ""
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_fallback_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar")
                    }
                }
            }
        }

        item {
            FccSectionCard(
                title = "Ferramentas Web",
                subtitle = "Políticas de busca e leitura web do servidor",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ativar Ferramentas Web", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("ENABLE_WEB_SERVER_TOOLS", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Switch(checked = enableWebTools, onCheckedChange = { enableWebTools = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Permitir Redes Privadas", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("WEB_FETCH_ALLOW_PRIVATE_NETWORKS", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Switch(checked = allowPrivateNet, onCheckedChange = { allowPrivateNet = it })
                }
            }
        }

        item {
            Button(
                onClick = {
                    onApplyModelConfig(
                        defaultModel,
                        fableModel,
                        opusModel,
                        sonnetModel,
                        haikuModel,
                        reasoningPolicy,
                        reasoningFable,
                        reasoningOpus,
                        reasoningSonnet,
                        reasoningHaiku,
                        fallbacks.toList(),
                        enableWebTools,
                        allowPrivateNet,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("apply_models_button"),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar Configuração de Modelos")
            }
        }
    }

    if (showModelPicker) {
        ClaudeModelPickerDialog(
            config = config,
            onDismiss = { showModelPicker = false },
            onSelect = { modelRef, eff ->
                defaultModel = modelRef
                reasoningPolicy = eff
                onQuickSwitchModel(modelRef, eff)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelRefInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    effort: ReasoningPreference,
    effortOptions: List<ReasoningPreference>,
    onEffortChange: (ReasoningPreference) -> Unit,
) {
    val colors = LocalFccColors.current
    var showMenu by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { showMenu = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Escolher")
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    suggestions.take(25).forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                onValueChange(s)
                                showMenu = false
                            },
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            effortOptions.forEach { opt ->
                FilterChip(
                    selected = effort == opt,
                    onClick = { onEffortChange(opt) },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}
