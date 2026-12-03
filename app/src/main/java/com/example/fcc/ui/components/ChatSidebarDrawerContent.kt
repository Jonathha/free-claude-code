package com.example.fcc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
) {
    val colors = LocalFccColors.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchOpen) { if (!searchOpen) searchQuery = "" }
    BackHandler(enabled = searchOpen) { onSearchOpenChange(false) }
    val filteredConversations = remember(conversations, searchQuery) {
        conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }
    // Search is a mode of the drawer: the sheet grows to full width instead of opening another screen.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val sheetMinWidth by animateDpAsState(if (searchOpen) screenWidth else 272.dp, tween(260), label = "sidebar_min_width")
    val sheetMaxWidth by animateDpAsState(if (searchOpen) screenWidth else 320.dp, tween(260), label = "sidebar_max_width")
    val sheetCorner by animateDpAsState(if (searchOpen) 0.dp else 16.dp, tween(260), label = "sidebar_corner")
    ModalDrawerSheet(
        drawerShape = RoundedCornerShape(topEnd = sheetCorner, bottomEnd = sheetCorner),
        drawerContainerColor = colors.panel,
        drawerContentColor = colors.textStrong,
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.widthIn(min = sheetMinWidth, max = sheetMaxWidth).fillMaxHeight().testTag("chat_sidebar_drawer"),
    ) {
        Column(modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding().imePadding()) {
            AnimatedContent(targetState = searchOpen, label = "sidebar_title") { open ->
                if (open) {
                    Text(
                        text = if (searchQuery.isBlank()) "Conversas recentes" else "Resultados",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textStrong,
                        modifier = Modifier.padding(start = 22.dp, top = 20.dp, bottom = 4.dp),
                    )
                } else {
                    SidebarHeader()
                }
            }
            SidebarConversationList(
                filteredConversations, activeConversationId, dateFmt, onSelectConversation, onDeleteConversation,
                emptyText = if (searchQuery.isBlank()) {
                    "Suas conversas salvas aparecerão aqui."
                } else {
                    "Nenhuma conversa encontrada."
                },
            )
            AnimatedVisibility(visible = !searchOpen) { HorizontalDivider(color = colors.line) }
            SidebarSettingsFooter(
                searchOpen = searchOpen, searchQuery = searchQuery, onSearchChange = { searchQuery = it },
                onToggleSearch = { onSearchOpenChange(!searchOpen) },
                onNewChat = onNewChat, onOpenSettings = onOpenSettings,
            )
        }
    }
}
