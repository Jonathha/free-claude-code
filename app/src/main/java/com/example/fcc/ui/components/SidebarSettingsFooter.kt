package com.example.fcc.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.ui.theme.LocalFccColors
import com.example.R

@Composable
internal fun SidebarSettingsFooter(
    searchOpen: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp).testTag("sidebar_settings_button")) {
            SidebarSettingsIcon()
        }
        Surface(
            onClick = onToggleSearch,
            enabled = !searchOpen,
            shape = CircleShape,
            color = colors.panelStrong,
            border = BorderStroke(1.dp, colors.lineStrong),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Crossfade(
                targetState = searchOpen,
                animationSpec = tween(SidebarSearchMorphMillis),
                label = "sidebar_search_capsule",
            ) { open ->
                if (open) SidebarSearchInputContent(searchQuery, onSearchChange) else SidebarSearchPillContent()
            }
        }
        Crossfade(
            targetState = searchOpen,
            animationSpec = tween(SidebarSearchMorphMillis),
            label = "sidebar_end_button",
        ) { open ->
            if (open) {
                Surface(
                    onClick = onToggleSearch,
                    shape = CircleShape,
                    color = colors.panelStrong,
                    border = BorderStroke(1.dp, colors.lineStrong),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, "Fechar pesquisa", tint = colors.textStrong)
                    }
                }
            } else {
                Surface(
                    onClick = onNewChat,
                    shape = CircleShape,
                    color = colors.textStrong,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp).testTag("sidebar_new_chat_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sidebar_notebook_pencil),
                            contentDescription = "Nova conversa",
                            tint = colors.bg,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarSearchPillContent() {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(20.dp))
        Text(
            "Pesquisar sessões e projetos",
            color = colors.muted,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun SidebarSearchInputContent(value: String, onValueChange: (String) -> Unit) {
    val colors = LocalFccColors.current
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
                modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = colors.textStrong),
            )
        }
    }
}
