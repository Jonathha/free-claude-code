package com.example

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.SidebarConversationList
import com.example.fcc.ui.components.SidebarSettingsFooter
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun ConversationSearchOverlay(viewModel: FccViewModel, ui: AppUiState) {
    val colors = LocalFccColors.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val closeSearch = { ui.showConversationSearch = false }
    BackHandler(enabled = ui.showConversationSearch) { closeSearch() }
    AnimatedVisibility(
        visible = ui.showConversationSearch,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 28 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 28 },
    ) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(conversations, query) {
            conversations.filter { it.title.contains(query, ignoreCase = true) }
        }
        Surface(
            modifier = Modifier.fillMaxSize().testTag("conversation_search_screen"),
            color = colors.panel,
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Text(
                    text = if (query.isBlank()) "Conversas recentes" else "Resultados",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textStrong,
                    modifier = Modifier.padding(start = 22.dp, top = 20.dp, bottom = 4.dp),
                )
                SidebarConversationList(
                    conversations = filtered,
                    activeConversationId = activeConversationId,
                    dateFmt = dateFmt,
                    onSelectConversation = { id ->
                        closeSearch()
                        viewModel.selectConversation(id)
                        ui.closeDrawer()
                    },
                    onDeleteConversation = viewModel::deleteConversation,
                    emptyText = if (query.isBlank()) {
                        "Suas conversas salvas aparecerão aqui."
                    } else {
                        "Nenhuma conversa encontrada."
                    },
                )
                SidebarSettingsFooter(
                    searchOpen = true, searchQuery = query,
                    onSearchChange = { query = it }, onToggleSearch = closeSearch,
                    onNewChat = {
                        closeSearch()
                        viewModel.startNewChat()
                        ui.closeDrawer()
                    },
                    onOpenSettings = {
                        closeSearch()
                        ui.scope.launch {
                            ui.drawerState.close()
                            ui.showSettings = true
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .widthIn(max = 320.dp)
                        .padding(start = 10.dp, end = 10.dp, bottom = 20.dp),
                )
            }
        }
    }
}
