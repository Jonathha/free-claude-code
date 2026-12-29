package com.example

import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.ChatSidebarDrawerContent
import kotlinx.coroutines.launch

@Composable
internal fun AppSidebar(config: FccConfig, viewModel: FccViewModel, ui: AppUiState) {
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    LaunchedEffect(ui.drawerState.currentValue) {
        if (ui.drawerState.currentValue == DrawerValue.Closed) ui.showConversationSearch = false
    }
    val subtitle = sidebarStatusSubtitle(config, serverState is ProxyServerState.Running)
    ChatSidebarDrawerContent(
        conversations = conversations,
        activeConversationId = activeConversationId,
        statusSubtitle = subtitle,
        onNewChat = {
            viewModel.startNewChat()
            ui.closeDrawer()
        },
        onSelectConversation = { id ->
            viewModel.selectConversation(id)
            ui.closeDrawer()
        },
        onDeleteConversation = viewModel::deleteConversation,
        onToggleConversationPin = viewModel::toggleConversationPin,
        onRenameConversation = viewModel::renameConversation,
        drawerOpen = ui.drawerState.isOpen,
        searchOpen = ui.showConversationSearch,
        onSearchOpenChange = { ui.showConversationSearch = it },
        onOpenSettings = {
            ui.scope.launch {
                ui.drawerState.close()
                ui.openSettings()
            }
        },
    )
}
