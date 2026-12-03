package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatSidebarDrawerContent(
    conversations: List<ChatConversationSummary>,
    activeConversationId: String?,
    statusSubtitle: String,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalFccColors.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    val filteredConversations = remember(conversations, searchQuery) {
        conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }
    ModalDrawerSheet(
        drawerContainerColor = colors.panel,
        drawerContentColor = colors.textStrong,
        modifier = Modifier.widthIn(min = 272.dp, max = 320.dp).fillMaxHeight().testTag("chat_sidebar_drawer"),
    ) {
        Column(modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding()) {
            SidebarHeader(onNewChat = onNewChat)
            SidebarConversationList(
                conversations = filteredConversations,
                activeConversationId = activeConversationId,
                dateFmt = dateFmt,
                onSelectConversation = onSelectConversation,
                onDeleteConversation = onDeleteConversation,
            )
            SidebarSearchField(value = searchQuery, onValueChange = { searchQuery = it })
            SidebarSettingsFooter(statusSubtitle = statusSubtitle, onOpenSettings = onOpenSettings)
        }
    }
}


@Composable
private fun SidebarSearchField(value: String, onValueChange: (String) -> Unit) {
    val colors = LocalFccColors.current
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = colors.panelStrong,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.muted)
            androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        "Pesquisar conversas",
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = colors.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
