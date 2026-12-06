package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PickerHeader(title: String, back: Boolean, action: () -> Unit) {
    val colors = LocalFccColors.current
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textStrong,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 52.dp))
        IconButton(onClick = action, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(if (back) Icons.Default.ArrowBack else Icons.Default.Close,
                contentDescription = if (back) "Voltar" else "Fechar", tint = colors.textStrong)
        }
    }
}

@Composable
internal fun PickerGroup(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalFccColors.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.panelStrong), content = content)
}

@Composable
internal fun PickerRow(
    title: String, description: String? = null, selected: Boolean = false,
    value: String? = null, arrow: Boolean = false, recommended: Boolean = false,
    selectable: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    val colors = LocalFccColors.current
    val interaction = if (selectable) Modifier.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        else Modifier.clickable(enabled = enabled, onClick = onClick)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).then(interaction)
        .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, fontSize = 18.sp, color = colors.textStrong,
                    modifier = Modifier.weight(1f, fill = false), overflow = TextOverflow.Ellipsis, maxLines = 3)
                if (recommended) Text("Recomendado", fontSize = 12.sp, color = colors.muted,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(colors.panel)
                        .padding(horizontal = 8.dp, vertical = 4.dp))
            }
            if (description != null) Text(description, fontSize = 13.sp, color = colors.muted)
        }
        if (value != null) Text(value, fontSize = 16.sp, color = colors.muted)
        if (selected) Icon(Icons.Default.Check, "Selecionado", tint = Color(0xFF71A9E1), modifier = Modifier.size(24.dp))
        if (arrow) Icon(Icons.Default.KeyboardArrowRight, null, tint = colors.muted)
    }
}

@Composable
internal fun PickerDivider() {
    HorizontalDivider(color = LocalFccColors.current.line)
}

@Composable
internal fun PickerMainPage(
    provider: String, models: List<String>, selected: String, effort: ReasoningPreference,
    onModel: (String) -> Unit, onEffort: () -> Unit,
    onOther: () -> Unit, onCustom: () -> Unit,
) {
    if (models.isEmpty()) {
        Text("Nenhum modelo compatível encontrado.", color = LocalFccColors.current.muted, modifier = Modifier.padding(12.dp))
    } else PickerModelGroup(models, selected, provider, onModel)
    PickerGroup { PickerRow("Esforço", value = pickerEffortLabel(effort), arrow = true, onClick = onEffort) }
    if (provider == "deepseek") PickerGroup { PickerRow("Modelo personalizado", arrow = true, onClick = onCustom) }
    PickerGroup { PickerRow("Mais modelos", arrow = true, onClick = onOther) }
}

@Composable
internal fun PickerEffortPage(selected: ReasoningPreference, choose: (ReasoningPreference) -> Unit) {
    PickerGroup {
        pickerEfforts.forEachIndexed { index, level ->
            if (index > 0) PickerDivider()
            PickerRow(pickerEffortLabel(level), selected = selected == level,
                recommended = level == ReasoningPreference.MEDIUM, selectable = true, onClick = { choose(level) })
        }
    }
    Text("Mais esforço significa uma análise mais aprofundada quando a tarefa exige, mas pode levar mais tempo.",
        color = LocalFccColors.current.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp))
}

@Composable
internal fun PickerOtherModelsPage(config: FccConfig, selected: String, choose: (String) -> Unit) {
    val currentProvider = ModelTarget.fromRef(selected).providerId
    val providers = remember(config, currentProvider) { pickerOtherProviders(config, currentProvider) }
    if (providers.isEmpty()) Text("Nenhum outro provedor conectado.", color = LocalFccColors.current.muted)
    providers.forEach { provider ->
        val models = pickerModels(config, provider)
        if (models.isNotEmpty()) {
            Text(com.example.fcc.model.ProviderCatalog.byId(provider)?.displayName ?: provider,
                color = LocalFccColors.current.muted, modifier = Modifier.padding(horizontal = 12.dp))
            PickerModelGroup(models, selected, provider, choose, allowWebSelection = true)
        }
    }
}

@Composable
internal fun PickerCustomModelPage(provider: String, choose: (String) -> Unit) {
    var model by rememberSaveable(provider) { mutableStateOf("") }
    val ref = pickerCustomModelRef(provider, model)
    OutlinedTextField(model, { model = it }, label = { Text("ID do modelo") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(onClick = { ref?.let(choose) },
        enabled = ref != null,
        modifier = Modifier.fillMaxWidth()) { Text("Selecionar") }
}

@Composable
private fun PickerModelGroup(
    models: List<String>, selected: String, provider: String, choose: (String) -> Unit,
    allowWebSelection: Boolean = false,
) {
    val automatic = provider == "deepseek_web"
    val enabled = !automatic || allowWebSelection
    PickerGroup {
        if (models.size > 7) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                itemsIndexed(models, key = { _, ref -> ref }) { index, ref ->
                    if (index > 0) PickerDivider()
                    PickerRow(pickerModelName(ref), pickerModelDescription(ref),
                        selected = ref == selected, selectable = true, onClick = { choose(ref) })
                }
            }
        } else models.forEachIndexed { index, ref ->
            if (index > 0) PickerDivider()
            PickerRow(pickerModelName(ref), pickerModelDescription(ref),
                selected = ref == selected || (automatic && !allowWebSelection),
                selectable = true, enabled = enabled, onClick = { choose(ref) })
        }
    }
}
