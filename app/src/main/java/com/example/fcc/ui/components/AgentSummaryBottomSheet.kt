package com.example.fcc.ui.components

import android.os.Build
import android.view.ViewGroup
import android.view.Window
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
import kotlinx.coroutines.flow.collect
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
        val window = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                statusBarColor = android.graphics.Color.TRANSPARENT
                navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 29) isNavigationBarContrastEnforced = false
            }
        }
        LaunchedEffect(window, density) {
            val dialogWindow = window ?: return@LaunchedEffect
            snapshotFlow { transition.value }.collect { fraction ->
                dialogWindow.updateSummaryBackdrop(fraction, with(density) { 12.dp.roundToPx() })
            }
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Fechar resumo", onClick = ::dismiss))
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                val topInset = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
                val full = (maxHeight - topInset - 12.dp).coerceAtLeast(1.dp)
                val partial = (maxHeight * 0.49f).coerceIn(1.dp, full)
                var dragHeight by remember(partial, full) { mutableStateOf<Dp?>(null) }
                val showResize = full > partial + 1.dp
                val settledHeight = if (expanded) full else partial
                val sheetHeight by animateDpAsState(
                    targetValue = dragHeight ?: settledHeight,
                    animationSpec = if (dragHeight == null) spring(stiffness = 550f) else snap(),
                    label = "agent_summary_height",
                )
                val currentHeight by rememberUpdatedState(sheetHeight)
                val scrollConnection = remember(partial, full, showResize, density) {
                    object : NestedScrollConnection {
                        // Dedo sobe (lista iria descer): expande o sheet primeiro, depois a lista rola.
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!showResize || available.y >= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                            val cur = dragHeight ?: currentHeight.coerceIn(partial, full)
                            if (cur >= full) return Offset.Zero
                            val applied = minOf(with(density) { (-available.y).toDp() }, full - cur)
                            val next = cur + applied
                            dragHeight = next
                            return Offset(0f, -with(density) { applied.toPx() })
                        }
                        // Dedo desce: a lista volta ao topo primeiro; só o que sobrar recolhe o sheet (nunca fecha).
                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (!showResize || available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                            val cur = dragHeight ?: currentHeight.coerceIn(partial, full)
                            if (cur <= partial) return Offset.Zero
                            val applied = minOf(with(density) { available.y.toDp() }, cur - partial)
                            val next = cur - applied
                            dragHeight = next
                            return Offset(0f, with(density) { applied.toPx() })
                        }
                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val cur = dragHeight ?: return Velocity.Zero
                            val start = if (expanded) full else partial
                            val travel = with(density) { (full - partial).toPx() }
                            expanded = settleSourcesAnchor(expanded, with(density) { (start - cur).toPx() },
                                available.y, travel, 0f, with(density) { 420.dp.toPx() }) == SourcesAnchor.Expanded
                            dragHeight = null
                            return if (available.y < 0f && cur >= full) Velocity.Zero else Velocity(0f, available.y)
                        }
                    }
                }
                Surface(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().height(sheetHeight.coerceIn(partial, full))
                        .graphicsLayer { translationY = (1f - transition.value) * size.height }
                        .testTag("agent_summary_sheet").semantics { paneTitle = "Resumo" },
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = colors.panel, contentColor = colors.textStrong,
                ) {
                    Column(Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 16.dp)) {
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
                                .clip(CircleShape).background(colors.lineStrong))
                            AgentSummarySheetHeader(
                                title = selected?.let { if (it.status == AgentStepStatus.ERROR && !activityTitle(it).startsWith("Falhou:")) "Falhou: ${activityTitle(it)}" else activityTitle(it) } ?: "Resumo",
                                onDismiss = ::dismiss,
                                onBack = if (selectedId != null) ({ selectedId = null }) else null,
                            )
                        }
                        AnimatedContent(targetState = selectedId,
                            modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(scrollConnection),
                            label = "agent_activity_navigation") { id ->
                            val step = steps.firstOrNull { it.id == id && hasActivityDetails(it) }
                            if (step == null) {
                                Box(Modifier.onSizeChanged { if (selectedId == null) timelineHeightPx = it.height }) {
                                    AgentSummaryTimelineList(steps, isStreaming, activePhase, activePhaseLabel, timelineState) { selectedId = it.id }
                                }
                            } else detailStates.SaveableStateProvider(step.id) {
                                AgentSummaryDetail(step, with(density) { timelineHeightPx.toDp() }) {}
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Window.updateSummaryBackdrop(fraction: Float, blurRadiusPx: Int) {
    setDimAmount(0.37f * fraction.coerceIn(0f, 1f))
    if (Build.VERSION.SDK_INT >= 31) {
        val radius = (blurRadiusPx * fraction.coerceIn(0f, 1f)).toInt()
        val params = attributes
        if (params.blurBehindRadius != radius) {
            params.blurBehindRadius = radius
            attributes = params
        }
        if (radius > 0) addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        else clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    }
}
