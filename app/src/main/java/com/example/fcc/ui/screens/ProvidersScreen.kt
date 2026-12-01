package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult
import com.example.fcc.ui.components.FccSectionCard
import com.example.fcc.ui.components.QuotaDisclaimerBanner
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors

private enum class ProviderFilter(val label: String) {
    ALL("Todos (61+)"),
    CONFIGURED("Configurados"),
    NEEDS_SETUP("Pendentes"),
    LOCAL("Local"),
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProvidersScreen(
    config: FccConfig,
    checkResults: Map<String, ProviderCheckResult>,
    testingProviderId: String?,
    refreshingAll: Boolean,
    onRefreshAllModels: () -> Unit,
    onTestProvider: (String) -> Unit,
    onSaveProvider: (providerId: String, keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onSaveCustomProvider: (CustomProviderDef) -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    val colors = LocalFccColors.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProviderFilter.ALL) }
    var selectedProvider by remember { mutableStateOf<ProviderDescriptor?>(null) }
    var showAddCustom by remember { mutableStateOf(false) }
    var showRuntimeAdvanced by remember { mutableStateOf(false) }

    val filteredProviders = remember(config, search, filter) {
        val q = search.trim().lowercase()
        ProviderCatalog.ALL.filter { p ->
            val matchesQuery = q.isEmpty() ||
                p.displayName.lowercase().contains(q) ||
                p.providerId.lowercase().contains(q)
            val matchesFilter = when (filter) {
                ProviderFilter.ALL -> true
                ProviderFilter.CONFIGURED -> p.isConfigured(config)
                ProviderFilter.NEEDS_SETUP -> !p.isConfigured(config)
                ProviderFilter.LOCAL -> p.isLocal
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("providers_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            QuotaDisclaimerBanner()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRefreshAllModels,
                    enabled = !refreshingAll,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("refresh_models_button"),
                ) {
                    if (refreshingAll) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Atualizar Modelos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { showAddCustom = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_custom_provider_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Provedor Extra", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Buscar 61 provedores (Gemini, ChatGPT, Groq...)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("providers_search_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProviderFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                    )
                }
            }
        }

        if (config.customProviders.isNotEmpty()) {
            item {
                Text(
                    text = "Provedores Customizados (${config.customProviders.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted,
                )
            }
            items(config.customProviders, key = { "custom_${it.providerId}" }) { cp ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.lineStrong),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cp.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textStrong)
                            Text(
                                "${cp.providerId} • ${cp.baseUrl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onDeleteCustomProvider(cp.providerId) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir provedor customizado", tint = colors.error)
                        }
                    }
                }
            }
        }

        items(filteredProviders, key = { it.providerId }) { provider ->
            val configured = provider.isConfigured(config)
            val keysCount = config.apiKeysFor(provider.providerId).size
            val discoveredCount = config.discoveredModels[provider.providerId]?.size ?: 0
            val lastCheck = checkResults[provider.providerId]

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedProvider = provider }
                    .testTag("provider_card_${provider.providerId}"),
                shape = RoundedCornerShape(12.dp),
                color = colors.card,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (configured) colors.accent.copy(alpha = 0.45f) else colors.lineStrong,
                ),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = provider.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(provider.providerId)
                                    if (keysCount > 0) append(" • $keysCount chave(s)")
                                    if (discoveredCount > 0) append(" • $discoveredCount modelos")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            label = if (configured) "Conectado" else if (provider.isLocal) "Local" else "Configurar",
                            tone = if (configured) StatusTone.SUCCESS else if (provider.isLocal) StatusTone.INFO else StatusTone.NEUTRAL,
                        )
                    }
                    if (!provider.androidNote.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = provider.androidNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.warn,
                        )
                    }
                    if (lastCheck != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = lastCheck.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (lastCheck.ok) colors.accent else colors.error,
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showRuntimeAdvanced = !showRuntimeAdvanced },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (showRuntimeAdvanced) "Ocultar ajustes avançados do proxy" else "Configurações avançadas do proxy")
            }
        }

        if (showRuntimeAdvanced) {
            item {
                RuntimeSettingsCard(
                    config = config,
                    onSaveRuntime = onSaveRuntime,
                )
            }
        }
    }

    selectedProvider?.let { provider ->
        ModalBottomSheet(
            onDismissRequest = { selectedProvider = null },
            containerColor = colors.panel,
        ) {
            ProviderEditorSheet(
                provider = provider,
                config = config,
                checkResult = checkResults[provider.providerId],
                isTesting = testingProviderId == provider.providerId,
                onTest = { onTestProvider(provider.providerId) },
                onSave = { keys, baseUrl, proxyUrl, extraKey, extraVal ->
                    onSaveProvider(provider.providerId, keys, baseUrl, proxyUrl, extraKey, extraVal)
                    selectedProvider = null
                },
                onClose = { selectedProvider = null },
            )
        }
    }

    if (showAddCustom) {
        ModalBottomSheet(
            onDismissRequest = { showAddCustom = false },
            containerColor = colors.panel,
        ) {
            CustomProviderSheet(
                onSave = { def ->
                    onSaveCustomProvider(def)
                    showAddCustom = false
                },
                onClose = { showAddCustom = false },
            )
        }
    }
}

@Composable
private fun ProviderEditorSheet(
    provider: ProviderDescriptor,
    config: FccConfig,
    checkResult: ProviderCheckResult?,
    isTesting: Boolean,
    onTest: () -> Unit,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    val uriHandler = LocalUriHandler.current
    val keys = remember(provider.providerId) {
        mutableStateListOf<String>().apply {
            addAll(config.apiKeysFor(provider.providerId))
            if (isEmpty() && provider.staticCredential == null) add("")
        }
    }
    var revealKeys by remember { mutableStateOf(false) }
    var baseUrl by remember(provider.providerId) { mutableStateOf(config.baseUrlFor(provider.providerId)) }
    var proxyUrl by remember(provider.providerId) { mutableStateOf(config.providerProxies[provider.providerId].orEmpty()) }
    var extraVal by remember(provider.providerId) {
        mutableStateOf(provider.requiresExtraField?.let { config.providerExtraSettings[it] }.orEmpty())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(provider.displayName, style = MaterialTheme.typography.titleLarge, color = colors.textStrong)
                Text(provider.credentialEnv ?: provider.providerId, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            if (!provider.credentialUrl.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(provider.credentialUrl) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Obter Chave")
                }
            }
        }

        if (!provider.androidNote.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.warnBg,
                border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.4f)),
            ) {
                Text(
                    text = provider.androidNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warn,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        if (provider.staticCredential == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Chaves de API em ordem (#1, #2...)", style = MaterialTheme.typography.labelLarge, color = colors.textStrong)
                Row {
                    IconButton(onClick = { revealKeys = !revealKeys }) {
                        Icon(
                            if (revealKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Mostrar ou ocultar chaves",
                        )
                    }
                    IconButton(onClick = { keys.add("") }) {
                        Icon(Icons.Default.Add, contentDescription = "Adicionar chave")
                    }
                }
            }

            keys.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { keys[idx] = it },
                        label = { Text("Chave #${idx + 1}") },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        visualTransformation = if (revealKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("provider_key_input_$idx"),
                    )
                    if (idx > 0) {
                        IconButton(onClick = {
                            val item = keys.removeAt(idx)
                            keys.add(idx - 1, item)
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Subir chave")
                        }
                    }
                    if (idx < keys.lastIndex) {
                        IconButton(onClick = {
                            val item = keys.removeAt(idx)
                            keys.add(idx + 1, item)
                        }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Descer chave")
                        }
                    }
                    IconButton(onClick = { keys.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remover chave", tint = colors.error)
                    }
                }
            }
        }

        if (provider.baseUrlEditable || provider.isLocal) {
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("URL Base") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (provider.requiresExtraField != null) {
            OutlinedTextField(
                value = extraVal,
                onValueChange = { extraVal = it },
                label = { Text(provider.extraFieldLabel ?: provider.requiresExtraField) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = proxyUrl,
            onValueChange = { proxyUrl = it },
            label = { Text("Proxy HTTP/SOCKS opcional") },
            placeholder = { Text("http://127.0.0.1:7890") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (checkResult != null) {
            Text(
                text = checkResult.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (checkResult.ok) colors.accent else colors.error,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val cleaned = keys.map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(cleaned, baseUrl, proxyUrl, provider.requiresExtraField, extraVal)
                    onTest()
                },
                enabled = !isTesting,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("test_provider_button"),
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Salvar e Testar")
            }
            Button(
                onClick = {
                    val cleaned = keys.map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(cleaned, baseUrl, proxyUrl, provider.requiresExtraField, extraVal)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("save_provider_button"),
            ) {
                Text("Salvar")
            }
        }
    }
}

@Composable
private fun CustomProviderSheet(
    onSave: (CustomProviderDef) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    var providerId by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var modelsCsv by remember { mutableStateOf("") }
    var apiFormat by remember { mutableStateOf("openai_chat") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Adicionar Provedor Customizado", style = MaterialTheme.typography.titleLarge, color = colors.textStrong)
        OutlinedTextField(
            value = providerId,
            onValueChange = { providerId = it.lowercase().replace(" ", "_") },
            label = { Text("ID do Provedor (ex.: meu_gateway)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Nome de Exibição") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("URL Base (OpenAI / Anthropic)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Chave de API") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = modelsCsv,
            onValueChange = { modelsCsv = it },
            label = { Text("IDs dos Modelos (separados por vírgula)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("openai_chat", "anthropic_messages", "gemini").forEach { fmt ->
                FilterChip(
                    selected = apiFormat == fmt,
                    onClick = { apiFormat = fmt },
                    label = { Text(fmt) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    val pid = providerId.trim()
                    if (pid.isNotEmpty() && baseUrl.isNotBlank()) {
                        onSave(
                            CustomProviderDef(
                                providerId = pid,
                                displayName = displayName.trim().ifBlank { pid },
                                baseUrl = baseUrl.trim(),
                                apiKeys = listOfNotNull(apiKey.trim().takeIf { it.isNotEmpty() }),
                                apiFormat = apiFormat,
                                modelIds = modelsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Adicionar Provedor")
            }
        }
    }
}

@Composable
private fun RuntimeSettingsCard(
    config: FccConfig,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    val colors = LocalFccColors.current
    var portStr by remember(config.port) { mutableStateOf(config.port.toString()) }
    var authEnabled by remember(config.proxyAuthEnabled) { mutableStateOf(config.proxyAuthEnabled) }
    var authToken by remember(config.proxyAuthToken) { mutableStateOf(config.proxyAuthToken) }
    var rateLimitStr by remember(config.providerRateLimit) { mutableStateOf(config.providerRateLimit.toString()) }
    var rateWindowStr by remember(config.providerRateWindow) { mutableStateOf(config.providerRateWindow.toString()) }
    var concStr by remember(config.providerMaxConcurrency) { mutableStateOf(config.providerMaxConcurrency.toString()) }
    var attemptsStr by remember(config.providerMaxAttempts) { mutableStateOf(config.providerMaxAttempts.toString()) }
    var timeoutStr by remember(config.httpReadTimeoutSec) { mutableStateOf(config.httpReadTimeoutSec.toInt().toString()) }

    FccSectionCard(
        title = "Proxy & Segurança",
        subtitle = "Restrito ao localhost (127.0.0.1)",
        trailing = {
            Icon(Icons.Default.Settings, contentDescription = null, tint = colors.muted)
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Autenticação do Proxy", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text("Exigir token Bearer/x-api-key no localhost", style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Switch(
                checked = authEnabled,
                onCheckedChange = { authEnabled = it },
                modifier = Modifier.testTag("runtime_auth_switch"),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = portStr,
                onValueChange = { portStr = it },
                label = { Text("Porta") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = authToken,
                onValueChange = { authToken = it },
                label = { Text("Token do Proxy") },
                singleLine = true,
                modifier = Modifier.weight(2f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = rateLimitStr,
                onValueChange = { rateLimitStr = it },
                label = { Text("Limite/Janela") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = rateWindowStr,
                onValueChange = { rateWindowStr = it },
                label = { Text("Janela (s)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = concStr,
                onValueChange = { concStr = it },
                label = { Text("Paralelo") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = attemptsStr,
                onValueChange = { attemptsStr = it },
                label = { Text("Tentativas") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = timeoutStr,
                onValueChange = { timeoutStr = it },
                label = { Text("Timeout (s)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = {
                onSaveRuntime(
                    portStr.toIntOrNull() ?: config.port,
                    authEnabled,
                    authToken.trim().ifBlank { "freecc" },
                    rateLimitStr.toIntOrNull() ?: config.providerRateLimit,
                    rateWindowStr.toIntOrNull() ?: config.providerRateWindow,
                    concStr.toIntOrNull() ?: config.providerMaxConcurrency,
                    attemptsStr.toIntOrNull() ?: config.providerMaxAttempts,
                    timeoutStr.toDoubleOrNull() ?: config.httpReadTimeoutSec,
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("save_runtime_button"),
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Aplicar Ajustes do Proxy")
        }
    }
}
