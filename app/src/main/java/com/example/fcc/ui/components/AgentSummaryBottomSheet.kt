package com.example.fcc.ui.components

import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

@Composable
fun AgentSummaryBottomSheet(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String,
    isStreaming: Boolean, onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val timelineState = rememberLazyListState()
    val density = LocalDensity.current
    var timelineHeightPx by remember { mutableIntStateOf(0) }
    val timelineCanScroll by remember(timelineState) {
        derivedStateOf {
            timelineState.layoutInfo.totalItemsCount > 0 &&
                (timelineState.canScrollForward || timelineState.canScrollBackward)
        }
    }
    var detailCanScroll by remember(selectedId) { mutableStateOf(false) }
    val detailStates = rememberSaveableStateHolder()
    val selected = steps.firstOrNull { it.id == selectedId && hasActivityDetails(it) }
    val transition = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { transition.animateTo(1f, tween(220)) }
    fun dismiss() {
        if (closing) return
        closing = true
        scope.launch {
            transition.animateTo(0f, tween(180))
            latestDismiss()
        }
    }
    Dialog(
        onDismissRequest = { if (selectedId != null) selectedId = null else dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false,
            dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            (dialogView.parent as? DialogWindowProvider)?.window?.apply {
                setDimAmount(0f)
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                statusBarColor = android.graphics.Color.TRANSPARENT
                navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 29) isNavigationBarContrastEnforced = false
            }
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = transition.value }
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Fechar resumo", onClick = ::dismiss))
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                val full = maxHeight - 8.dp
                val canResize = maxHeight >= 380.dp
                val partial = if (canResize) maxHeight * 0.49f else full
                var dragHeight by remember(partial, full) { mutableStateOf<Dp?>(null) }
                var panelHeightPx by remember { mutableIntStateOf(0) }
                val hasOverflow = if (selectedId == null) timelineCanScroll else detailCanScroll
                val showResize = canResize && (dragHeight != null || hasOverflow ||
                    with(density) { panelHeightPx.toDp() } > partial + 1.dp)
                val settledHeight = if (expanded) full else partial
                val sheetHeight by animateDpAsState(
                    targetValue = dragHeight ?: settledHeight,
                    animationSpec = if (dragHeight == null) spring(stiffness = 550f) else snap(),
                    label = "agent_summary_height",
                )
                val scrollConnection = remember(partial, full, showResize) {
                    object : NestedScrollConnection {
                        // Dedo sobe (lista iria descer): expande o sheet primeiro, depois a lista rola.
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!showResize || available.y >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                            val cur = dragHeight ?: sheetHeight.coerceIn(partial, full)
                            if (cur >= full) return Offset.Zero
                            val applied = minOf(with(density) { (-available.y).toDp() }, full - cur)
                            val next = cur + applied
                            if (next >= full) { expanded = true; dragHeight = null } else dragHeight = next
                            return Offset(0f, -with(density) { applied.toPx() })
                        }
                        // Dedo desce: a lista volta ao topo primeiro; só o que sobrar recolhe o sheet (nunca fecha).
                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (!showResize || available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                            val cur = dragHeight ?: sheetHeight.coerceIn(partial, full)
                            if (cur <= partial) return Offset.Zero
                            val applied = minOf(with(density) { available.y.toDp() }, cur - partial)
                            val next = cur - applied
                            if (next <= partial) { expanded = false; dragHeight = null } else dragHeight = next
                            return Offset(0f, with(density) { applied.toPx() })
                        }
                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val cur = dragHeight ?: return Velocity.Zero
                            expanded = when {
                                available.y < -600f -> true
                                available.y > 600f -> false
                                else -> cur > (partial + full) / 2
                            }
                            dragHeight = null
                            return available
                        }
                    }
                }
                Surface(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(max = sheetHeight.coerceIn(partial, full))
                        .graphicsLayer { translationY = (1f - transition.value) * size.height }
                        .onSizeChanged { panelHeightPx = it.height }
                        .testTag("agent_summary_sheet").semantics { paneTitle = "Resumo" },
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = colors.panel, contentColor = colors.textStrong,
                ) {
                    Column(Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 16.dp)) {
                        val currentHeight by rememberUpdatedState(sheetHeight)
                        Column(Modifier.fillMaxWidth().testTag("agent_summary_handle")
                            .semantics {
                                if (showResize) customActions = listOf(CustomAccessibilityAction(
                                    if (expanded) "Recolher resumo" else "Expandir resumo",
                                ) { expanded = !expanded; true })
                            }
                            // The header owns the resize gesture; the lists have no drag-to-dismiss parent.
                            .pointerInput(partial, full, showResize) {
                                if (!showResize) return@pointerInput
                                var start = partial
                                var movement = 0.dp
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        start = currentHeight.coerceIn(partial, full)
                                        movement = 0.dp
                                        dragHeight = start
                                    },
                                    onDragCancel = { dragHeight = null },
                                    onDragEnd = {
                                        if (movement >= 32.dp) expanded = true
                                        else if (movement <= (-32).dp) expanded = false
                                        dragHeight = null
                                    },
                                ) { change, amount ->
                                    change.consume()
                                    movement -= amount.toDp()
                                    dragHeight = (start + movement).coerceIn(partial, full)
                                }
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape).background(if (showResize) colors.lineStrong else Color.Transparent))
                            AgentSummarySheetHeader(
                                title = selected?.let { if (it.status == AgentStepStatus.ERROR && !activityTitle(it).startsWith("Falhou:")) "Falhou: ${activityTitle(it)}" else activityTitle(it) } ?: "Resumo",
                                onDismiss = ::dismiss,
                                onBack = if (selectedId != null) ({ selectedId = null }) else null,
                            )
                        }
                        AnimatedContent(targetState = selectedId,
                            modifier = Modifier.weight(1f, fill = false).fillMaxWidth().nestedScroll(scrollConnection),
                            label = "agent_activity_navigation") { id ->
                            val step = steps.firstOrNull { it.id == id && hasActivityDetails(it) }
                            if (step == null) {
                                Box(Modifier.onSizeChanged { if (selectedId == null) timelineHeightPx = it.height }) {
                                    AgentSummaryTimelineList(steps, isStreaming, activePhase, activePhaseLabel, timelineState) { selectedId = it.id }
                                }
                            } else detailStates.SaveableStateProvider(step.id) {
                                AgentSummaryDetail(step, with(density) { timelineHeightPx.toDp() }) {
                                    if (selectedId == step.id) detailCanScroll = it
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
