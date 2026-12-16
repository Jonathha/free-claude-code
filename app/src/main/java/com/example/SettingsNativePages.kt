package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.model.ThemeMode
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SettingsHomePage(
    themeMode: ThemeMode,
    initialScroll: Int,
    onScroll: (Int) -> Unit,
    onClose: () -> Unit,
    onOpen: (AppSettingsPage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
) {
    val scroll = rememberScrollState(initialScroll)
    DisposableEffect(scroll) { onDispose { onScroll(scroll.value) } }
    Column(modifier = Modifier.testTag("app_settings_home")) {
        SettingsPageTopBar(onBack = onClose, backIcon = Icons.Default.Close, label = "Fechar configurações")
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                SettingsPageTitle("Configurações")
                SettingsCard {
                    SettingsActionRow("Personalização", Icons.Default.Tune) { onOpen(AppSettingsPage.PERSONALIZATION) }
                }
                SettingsSectionLabel("App")
                SettingsCard {
                    SettingsActionRow("Voz e ditado", Icons.Default.Mic) { onOpen(AppSettingsPage.VOICE) }
                    SettingsRowDivider()
                    SettingsActionRow("Cofre de credenciais", Icons.Default.Lock) { onOpen(AppSettingsPage.VAULT) }
                    SettingsRowDivider()
                    SettingsActionRow("Memória", Icons.Default.Description) { onOpen(AppSettingsPage.MEMORY) }
                }
                SettingsSectionLabel("Aparência")
                SettingsCard {
                    Row(
                        Modifier.fillMaxWidth().selectableGroup().padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ThemeChoice("Claro", ThemeMode.LIGHT, themeMode, onThemeChange, Modifier.weight(1f))
                        ThemeChoice("Escuro", ThemeMode.DARK, themeMode, onThemeChange, Modifier.weight(1f))
                        ThemeChoice("Sistema", ThemeMode.SYSTEM, themeMode, onThemeChange, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(21.dp))
                SettingsCard {
                    SettingsActionRow("Painel técnico", Icons.Default.Terminal) { onOpen(AppSettingsPage.TECHNICAL) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun SettingsVoicePage(onBack: () -> Unit, onMicrophonePermission: () -> Unit) {
    Column(modifier = Modifier.testTag("app_settings_voice")) {
        SettingsPageTopBar(onBack = onBack, label = "Voltar para Configurações")
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                SettingsPageTitle("Voz e ditado")
                Text(
                    "O ditado usa o microfone para transcrever sua fala. Para ouvir uma resposta, toque no botão de leitura no chat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalFccColors.current.muted,
                    modifier = Modifier.padding(bottom = 21.dp),
                )
                SettingsCard {
                    SettingsActionRow("Permissão do microfone", Icons.Default.Mic, onClick = onMicrophonePermission)
                }
            }
        }
    }
}

@Composable
internal fun SettingsPageTopBar(
    onBack: () -> Unit,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    label: String = "Voltar",
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 592.dp).fillMaxWidth().height(58.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SettingsRoundAction(icon = backIcon, label = label, onClick = onBack)
            if (trailing != null) trailing()
        }
    }
}

@Composable
internal fun SettingsRoundAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalFccColors.current
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(50))
            .background(colors.card).border(1.dp, colors.line, RoundedCornerShape(50)),
    ) {
        Icon(icon, contentDescription = label, tint = colors.textStrong, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun SettingsPageTitle(title: String) {
    Text(
        title,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-1).sp,
        fontWeight = FontWeight.SemiBold,
        color = LocalFccColors.current.textStrong,
        modifier = Modifier.padding(top = 9.dp, bottom = 22.dp),
    )
}

@Composable
internal fun SettingsSectionLabel(title: String) {
    Text(
        title,
        color = LocalFccColors.current.muted,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 21.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    val colors = LocalFccColors.current
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
            .background(colors.card).border(1.dp, colors.line, RoundedCornerShape(19.dp)),
    ) { content() }
}

@Composable
internal fun SettingsActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 57.dp)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.textStrong, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(13.dp))
        Text(label, color = colors.textStrong, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.muted, modifier = Modifier.size(19.dp))
    }
}

@Composable
internal fun SettingsRowDivider() {
    Box(
        Modifier.fillMaxWidth().padding(start = 49.dp, end = 14.dp).height(1.dp)
            .background(LocalFccColors.current.line),
    )
}

@Composable
private fun ThemeChoice(
    label: String,
    mode: ThemeMode,
    selected: ThemeMode,
    onClick: (ThemeMode) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalFccColors.current
    val active = mode == selected
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (active) colors.info else Color.Transparent, RoundedCornerShape(12.dp))
            .selectable(selected = active, role = Role.RadioButton, onClick = { onClick(mode) })
            .padding(horizontal = 3.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            Modifier.widthIn(max = 82.dp).fillMaxWidth().height(44.dp)
                .clip(RoundedCornerShape(8.dp)).border(1.dp, colors.lineStrong, RoundedCornerShape(8.dp)),
        ) {
            Box(Modifier.weight(1f).height(44.dp).background(if (mode == ThemeMode.DARK) Color(0xFF232326) else Color(0xFFF6F6F5)))
            if (mode == ThemeMode.SYSTEM) Box(Modifier.weight(1f).height(44.dp).background(Color(0xFF232326)))
        }
        Text(
            label,
            fontSize = 13.sp,
            color = if (active) colors.textStrong else colors.muted,
            fontWeight = FontWeight.Medium,
        )
    }
}
