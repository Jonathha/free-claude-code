package com.example.fcc.ui.components

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat

@Composable
internal fun ColumnScope.SidebarConversationList(
    conversations: List<ChatConversationSummary>,
    activeConversationId: String?,
    dateFmt: SimpleDateFormat,
    onSelectConversation: (String) -> Unit,
    drawerOpen: Boolean,
    menuId: String?,
    onShowMenu: (String) -> Unit,
    onDismissMenu: () -> Unit,
    onTogglePin: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
    emptyText: String = "Suas conversas salvas aparecerão aqui.",
) {
    val colors = LocalFccColors.current
    if (conversations.isEmpty()) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    } else {
        val listState = rememberLazyListState()
        LaunchedEffect(drawerOpen) {
            if (!drawerOpen) listState.scrollToItem(0)
        }
        val placementAnimation = remember { spring<androidx.compose.ui.unit.IntOffset>(stiffness = 500f) }
        val removalAnimation = remember { tween<Float>(140) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val rowWidth = (maxWidth - 20.dp).coerceAtLeast(0.dp)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            ) {
                items(conversations, key = { it.id }) { conv ->
                    SidebarConversationRow(
                        conv = conv,
                        rowWidth = rowWidth,
                        isActive = conv.id == activeConversationId,
                        dateFmt = dateFmt,
                        onSelectConversation = onSelectConversation,
                        menuOpen = menuId == conv.id,
                        onShowMenu = { onShowMenu(conv.id) },
                        onDismissMenu = onDismissMenu,
                        onTogglePin = { onTogglePin(conv.id) },
                        onRename = { onRename(conv.id) },
                        onDelete = { onDelete(conv.id) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            placementSpec = placementAnimation,
                            fadeOutSpec = removalAnimation,
                        ),
                    )
                }
            }
        }
    }
}
