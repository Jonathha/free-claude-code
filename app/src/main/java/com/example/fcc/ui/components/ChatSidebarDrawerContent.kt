package com.example.fcc.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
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
    val activityTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val activityBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val searchVisibility = remember { MutableTransitionState(false) }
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
                onToggleSearch = {
                    searchQuery = ""
                    searchVisibility.targetState = true
                },
                onNewChat = onNewChat, onOpenSettings = onOpenSettings,
            )
        }
    }

    if (searchVisibility.currentState || searchVisibility.targetState) {
        val closeSearch = {
            searchVisibility.targetState = false
        }
        Dialog(
            onDismissRequest = closeSearch,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.setWindowAnimations(0)
                dialogWindow?.setDimAmount(0f)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                }
            }
            AnimatedVisibility(
                visibleState = searchVisibility,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 28 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 28 },
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize().testTag("conversation_search_screen"),
                    color = colors.panel,
                ) {
                    val imeInset = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                    Column(
                        Modifier.fillMaxSize().padding(
                            top = activityTopInset,
                            bottom = maxOf(activityBottomInset, imeInset),
                        ),
                    ) {
                        Text(
                            text = if (searchQuery.isBlank()) "Conversas recentes" else "Resultados",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textStrong,
                            modifier = Modifier.padding(start = 22.dp, top = 20.dp, bottom = 4.dp),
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
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                .widthIn(max = 320.dp)
                                .padding(start = 10.dp, end = 10.dp, bottom = 20.dp),
                        )
                    }
                }
            }
        }
    }
}
