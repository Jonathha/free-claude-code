package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SidebarSettingsFooter(
    searchOpen: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (searchOpen) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.Menu, "Conversas", tint = colors.textStrong)
            }
            SidebarSearchInput(searchQuery, onSearchChange, Modifier.weight(1f))
            IconButton(
                onClick = { if (searchQuery.isNotEmpty()) onSearchChange("") else onToggleSearch() },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Default.Close, "Fechar pesquisa", tint = colors.textStrong)
            }
        } else {
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
                SidebarSettingsIcon()
            }
            Surface(
                shape = CircleShape,
                color = colors.panelStrong,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier.weight(1f).clickable(onClick = onToggleSearch),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(20.dp))
                    Text("Pesquisar", color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                shape = CircleShape,
                color = colors.accent,
                modifier = Modifier.clickable(onClick = onNewChat),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Edit, null, tint = colors.bg, modifier = Modifier.size(19.dp))
                    Text("Nova conversa", color = colors.bg, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SidebarSearchInput(value: String, onValueChange: (String) -> Unit, modifier: Modifier) {
    val colors = LocalFccColors.current
    Surface(
        shape = CircleShape,
        color = colors.panelStrong,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) Text("Pesquisar conversas", color = colors.muted, maxLines = 1)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = colors.textStrong),
                )
            }
        }
    }
}
