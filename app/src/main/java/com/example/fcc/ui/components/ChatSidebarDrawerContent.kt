package com.example.fcc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.SimpleDateFormat
import java.util.Locale

/** Single duration shared by every part of the search morph so they start and land together. */
internal const val SidebarSearchMorphMillis = 260

private val SidebarMinWidth = 272.dp
private val SidebarMaxWidth = 320.dp
private val SidebarCorner = 16.dp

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
    onToggleConversationPin: (String) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    drawerOpen: Boolean,
) {
    val colors = LocalFccColors.current
    val density = LocalDensity.current
    var usableHeightPx by remember { mutableIntStateOf(Int.MAX_VALUE) }
    // Reserve room for at least one conversation and the search controls in short windows.
    val showHeader = usableHeightPx >= with(density) { (144.dp + 48.dp * fontScale).roundToPx() }
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    var menuId by remember { mutableStateOf<String?>(null) }
    var dialogId by remember { mutableStateOf<String?>(null) }
    var renameDialog by remember { mutableStateOf(false) }
    LaunchedEffect(drawerOpen) {
        if (!drawerOpen) { menuId = null; dialogId = null }
    }
    LaunchedEffect(searchOpen, searchQuery) { menuId = null }
    LaunchedEffect(searchOpen) { if (!searchOpen) searchQuery = "" }
    BackHandler(enabled = searchOpen) { onSearchOpenChange(false) }
    val filteredConversations = remember(conversations, searchQuery) {
        conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }
    // Search is a mode of the drawer: the sheet grows to full width instead of opening another screen.
    // The progress State is only read inside layout/outline code (never here), so the morph re-lays out
    // the sheet each frame without recomposing it.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val searchProgress = animateFloatAsState(
        targetValue = if (searchOpen) 1f else 0f,
        animationSpec = tween(SidebarSearchMorphMillis, easing = FastOutSlowInEasing),
        label = "sidebar_search_progress",
    )
    val sheetShape = remember(screenWidth) {
        SidebarSheetShape(closedWidth = minOf(SidebarMaxWidth, screenWidth), fullWidth = screenWidth)
    }
    ModalDrawerSheet(
        drawerShape = sheetShape,
        drawerContainerColor = colors.panel,
        drawerContentColor = colors.textStrong,
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.sidebarSearchWidth(searchProgress, screenWidth).fillMaxHeight().testTag("chat_sidebar_drawer"),
    ) {
        Column(modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding()
            .imePadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .onSizeChanged { usableHeightPx = it.height }) {
            if (showHeader) AnimatedContent(
                targetState = searchOpen,
                transitionSpec = {
                    fadeIn(tween(SidebarSearchMorphMillis - 80, delayMillis = 80)) togetherWith
                        fadeOut(tween(80)) using
                        SizeTransform { _, _ -> tween(SidebarSearchMorphMillis, easing = FastOutSlowInEasing) }
                },
                label = "sidebar_title",
            ) { open ->
                if (open) {
                    Text(
                        text = if (searchQuery.isBlank()) "Conversas recentes" else "Resultados",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textStrong,
                        modifier = Modifier.padding(start = 22.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                    )
                } else {
                    SidebarHeader()
                }
            }
            SidebarConversationList(
                filteredConversations, activeConversationId, dateFmt, onSelectConversation,
                drawerOpen = drawerOpen,
                menuId = if (drawerOpen) menuId else null,
                onShowMenu = { menuId = it },
                onDismissMenu = { menuId = null },
                onTogglePin = { menuId = null; onToggleConversationPin(it) },
                onRename = { menuId = null; renameDialog = true; dialogId = it },
                onDelete = { menuId = null; renameDialog = false; dialogId = it },
                emptyText = if (searchQuery.isBlank()) {
                    "Suas conversas salvas aparecerão aqui."
                } else {
                    "Nenhuma conversa encontrada."
                },
            )
            AnimatedVisibility(
                visible = showHeader && !searchOpen,
                enter = fadeIn(tween(SidebarSearchMorphMillis)) +
                    expandVertically(tween(SidebarSearchMorphMillis, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(SidebarSearchMorphMillis)) +
                    shrinkVertically(tween(SidebarSearchMorphMillis, easing = FastOutSlowInEasing)),
            ) { HorizontalDivider(color = colors.line) }
            SidebarSettingsFooter(
                searchOpen = searchOpen, searchQuery = searchQuery, onSearchChange = { searchQuery = it },
                onToggleSearch = { onSearchOpenChange(!searchOpen) },
                onNewChat = onNewChat, onOpenSettings = onOpenSettings,
            )
        }
    }
    val dialogTarget = conversations.firstOrNull { it.id == dialogId }
    if (drawerOpen && dialogTarget != null) {
        SidebarConversationDialog(
            conversation = dialogTarget,
            rename = renameDialog,
            onDismiss = { dialogId = null },
            onRename = { title -> onRenameConversation(dialogTarget.id, title); dialogId = null },
            onDelete = { onDeleteConversation(dialogTarget.id); dialogId = null },
        )
    }
}

/**
 * Same constraints as `widthIn(min, max)` interpolated from the drawer range to [fullWidth],
 * but the animated value is read in the layout phase, so only measure/placement run per frame.
 */
private fun Modifier.sidebarSearchWidth(progress: State<Float>, fullWidth: Dp): Modifier =
    layout { measurable, constraints ->
        val p = progress.value
        val minWidth = lerp(SidebarMinWidth, fullWidth, p).roundToPx()
        val maxWidth = lerp(SidebarMaxWidth, fullWidth, p).roundToPx().coerceAtLeast(minWidth)
        val target = Constraints(
            minWidth = minWidth,
            maxWidth = maxWidth,
            minHeight = constraints.minHeight,
            maxHeight = constraints.maxHeight,
        )
        val placeable = measurable.measure(constraints.constrain(target))
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

/**
 * End corners shrink from [SidebarCorner] to square as the sheet widens. The radius is derived from the
 * sheet's current width, which changes every frame of the morph, so the outline stays in sync without
 * a separate animation or recomposition.
 */
private class SidebarSheetShape(
    private val closedWidth: Dp,
    private val fullWidth: Dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val closedPx = with(density) { closedWidth.toPx() }
        val fullPx = with(density) { fullWidth.toPx() }
        val widened = if (fullPx > closedPx) ((size.width - closedPx) / (fullPx - closedPx)).coerceIn(0f, 1f) else 0f
        val radiusPx = with(density) { SidebarCorner.toPx() } * (1f - widened)
        return RoundedCornerShape(topEnd = radiusPx, bottomEnd = radiusPx)
            .createOutline(size, layoutDirection, density)
    }
}
