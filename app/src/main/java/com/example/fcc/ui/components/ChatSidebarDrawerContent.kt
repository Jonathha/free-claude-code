package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var searchOpen by remember { mutableStateOf(false) }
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
            SidebarHeader()
            SidebarConversationList(
                conversations, activeConversationId, dateFmt, onSelectConversation, onDeleteConversation,
            )
            HorizontalDivider(color = colors.line)
            SidebarSettingsFooter(
                searchOpen = false, searchQuery = "", onSearchChange = {},
                onToggleSearch = { searchOpen = true },
                onNewChat = onNewChat, onOpenSettings = onOpenSettings,
            )
        }
    }

    if (searchOpen) {
        val closeSearch = {
            searchOpen = false
            searchQuery = ""
        }
        Dialog(
            onDismissRequest = closeSearch,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight().testTag("conversation_search_screen"),
                color = colors.panel,
            ) {
                Column {
                    Text(
                        text = if (searchQuery.isBlank()) "Recentes" else "Resultados",
                        color = colors.muted,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    )
                    SidebarConversationList(
                        conversations = filteredConversations,
                        activeConversationId = activeConversationId,
                        dateFmt = dateFmt,
                        onSelectConversation = {
                            closeSearch()
                            onSelectConversation(it)
                        },
                        onDeleteConversation = onDeleteConversation,
                        emptyText = if (searchQuery.isBlank()) {
                            "Suas conversas salvas aparecerão aqui."
                        } else {
                            "Nenhuma conversa encontrada."
                        },
                    )
                    SidebarSettingsFooter(
                        searchOpen = true, searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it }, onToggleSearch = closeSearch,
                        onNewChat = onNewChat, onOpenSettings = onOpenSettings,
                    )
                }
            }
        }
    }
}
