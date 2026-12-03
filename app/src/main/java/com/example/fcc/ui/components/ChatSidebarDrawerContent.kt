package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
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
    onOpenSearch: () -> Unit,
) {
    val colors = LocalFccColors.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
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
                onToggleSearch = onOpenSearch,
                onNewChat = onNewChat, onOpenSettings = onOpenSettings,
            )
        }
    }
}
