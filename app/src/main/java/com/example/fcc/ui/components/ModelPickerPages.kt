package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.textStrong,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 52.dp).semantics { heading() })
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
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).then(interaction)
        .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, fontSize = 16.sp, color = colors.textStrong,
                    modifier = Modifier.weight(1f, fill = false), overflow = TextOverflow.Ellipsis, maxLines = 3)
                if (recommended) Text("Recomendado", fontSize = 12.sp, color = colors.muted)
            }
            if (description != null) Text(description, fontSize = 13.sp, color = colors.muted)
        }
        if (value != null || selected || arrow) Spacer(Modifier.width(8.dp))
        if (value != null) Text(value, fontSize = 16.sp, color = colors.muted)
        if (selected) Icon(Icons.Default.Check, "Selecionado", tint = if (colors.isDark) Color(0xFF88B8ED) else Color(0xFF2563EB), modifier = Modifier.size(20.dp))
        if (arrow) Icon(Icons.Default.KeyboardArrowRight, null, tint = colors.muted)
    }
}

@Composable
internal fun PickerDivider() {
    HorizontalDivider(color = LocalFccColors.current.line)
}

internal fun LazyListScope.PickerMainPage(
    provider: String, models: List<String>, selected: String, effort: ReasoningPreference,
    onModel: (String) -> Unit, onEffort: () -> Unit,
    onOther: () -> Unit, onCustom: () -> Unit,
) {
    if (models.isEmpty()) {
        item { Text("Nenhum modelo compatível encontrado.", color = LocalFccColors.current.muted, modifier = Modifier.padding(12.dp)) }
    } else pickerModelGroup(models, selected, provider, onModel)
    item {
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PickerGroup { PickerRow("Esforço", value = pickerEffortLabel(effort), arrow = true, onClick = onEffort) }
            if (provider == "deepseek") PickerGroup { PickerRow("Modelo personalizado", arrow = true, onClick = onCustom) }
            PickerGroup { PickerRow("Mais modelos", arrow = true, onClick = onOther) }
        }
    }
}

@Composable
internal fun PickerEffortPage(selected: ReasoningPreference, choose: (ReasoningPreference) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PickerGroup {
            pickerEfforts.forEachIndexed { index, level ->
                if (index > 0) PickerDivider()
                val description = when (level) {
                    ReasoningPreference.LOW -> "Análise essencial e rápida"
                    ReasoningPreference.MEDIUM -> "Equilíbrio entre velocidade e profundidade"
                    ReasoningPreference.HIGH -> "Análises e verificações aprofundadas"
                    ReasoningPreference.XHIGH -> "Investigação mais detalhada"
                    ReasoningPreference.MAX -> "Máxima profundidade útil"
                    else -> null
                }
                PickerRow(pickerEffortLabel(level), description = description, selected = selected == level,
                    recommended = level == ReasoningPreference.MEDIUM, selectable = true, onClick = { choose(level) })
            }
        }
        Text("Mais esforço significa uma análise mais aprofundada quando a tarefa exige, mas pode levar mais tempo.",
            color = LocalFccColors.current.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

internal fun LazyListScope.PickerOtherModelsPage(config: FccConfig, selected: String, choose: (String) -> Unit) {
    val currentProvider = ModelTarget.fromRef(selected).providerId
    val providers = pickerOtherProviders(config, currentProvider)
    if (providers.isEmpty()) item { Text("Nenhum outro provedor conectado.", color = LocalFccColors.current.muted) }
    providers.forEach { provider ->
        val models = pickerModels(config, provider)
        if (models.isNotEmpty()) {
            item(key = "provider:$provider") {
                Text(com.example.fcc.model.ProviderCatalog.byId(provider)?.displayName ?: provider,
                    color = LocalFccColors.current.muted, modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp))
            }
            pickerModelGroup(models, selected, provider, choose, allowWebSelection = true)
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}

@Composable
internal fun PickerCustomModelPage(provider: String, choose: (String) -> Unit) {
    var model by rememberSaveable(provider) { mutableStateOf("") }
    val ref = pickerCustomModelRef(provider, model)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(model, { model = it }, label = { Text("ID do modelo") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { ref?.let(choose) },
            enabled = ref != null,
            modifier = Modifier.fillMaxWidth()) { Text("Selecionar") }
    }
}

private fun LazyListScope.pickerModelGroup(
    models: List<String>, selected: String, provider: String, choose: (String) -> Unit,
    allowWebSelection: Boolean = false,
) {
    val automatic = provider == "deepseek_web"
    val enabled = !automatic || allowWebSelection
    itemsIndexed(models, key = { _, ref -> "model:$ref" }) { index, ref ->
        val colors = LocalFccColors.current
        val shape = RoundedCornerShape(
            topStart = if (index == 0) 16.dp else 0.dp,
            topEnd = if (index == 0) 16.dp else 0.dp,
            bottomStart = if (index == models.lastIndex) 16.dp else 0.dp,
            bottomEnd = if (index == models.lastIndex) 16.dp else 0.dp,
        )
        Column(Modifier.fillMaxWidth().clip(shape).background(colors.panelStrong)) {
            if (index > 0) PickerDivider()
            PickerRow(pickerModelName(ref), pickerModelDescription(ref),
                selected = ref == selected || (automatic && !allowWebSelection),
                selectable = true, enabled = enabled, onClick = { choose(ref) })
        }
    }
}
