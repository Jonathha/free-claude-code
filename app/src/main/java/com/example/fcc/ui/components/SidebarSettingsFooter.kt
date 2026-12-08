package com.example.fcc.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = maxWidth < 260.dp
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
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
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .testTag("sidebar_search_capsule")
                    .then(if (!searchOpen) Modifier.semantics { contentDescription = "Pesquisar conversas" } else Modifier),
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
}

@Composable
private fun SidebarSearchPillContent() {
    val colors = LocalFccColors.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        val horizontalPadding = if (maxWidth < 64.dp) 4.dp else 12.dp
        val textWidth = (maxWidth - horizontalPadding * 2 - 28.dp).coerceAtLeast(0.dp)
        val style = LocalTextStyle.current.copy(fontSize = 10.sp, lineHeight = 12.sp)
        val measurer = rememberTextMeasurer()
        val widthPx = with(LocalDensity.current) { textWidth.roundToPx() }
        val label = remember(measurer, style, widthPx) {
            listOf("Pesquisar sessões e projetos", "Pesquisar").firstOrNull { candidate ->
                widthPx > 0 && !measurer.measure(
                    text = androidx.compose.ui.text.AnnotatedString(candidate),
                    style = style,
                    maxLines = 2,
                    constraints = Constraints(maxWidth = widthPx),
                ).hasVisualOverflow
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (label == null) Arrangement.Center else Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            if (label != null) Text(
                label, color = colors.muted, style = style,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SidebarSearchInputContent(value: String, onValueChange: (String) -> Unit) {
    val colors = LocalFccColors.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = maxWidth < 96.dp
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!compact) Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(20.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) Text("Pesquisar conversas", color = colors.muted,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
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
}
