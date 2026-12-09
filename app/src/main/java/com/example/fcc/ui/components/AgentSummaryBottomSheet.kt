package com.example.fcc.ui.components

import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.ui.theme.LocalFccColors
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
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
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    var closeRequested by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = { if (selectedId != null) selectedId = null else closeRequested = true },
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
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val screen = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val topInset = WindowInsets.safeDrawing.getTop(density).toFloat()
            val full = (topInset + with(density) { 12.dp.toPx() }).coerceIn(0f, screen - 1f)
            val half = (screen * .51f).coerceAtLeast(full)
            val flingThreshold = with(density) { 420.dp.toPx() }
            val showResize = half - full > 1f
            val progress = remember(full, half, screen) { mutableFloatStateOf(screen) }
            var motion by remember { mutableStateOf<Job?>(null) }
            var anchor by remember(full, half, screen) { mutableStateOf<Boolean?>(null) }

            fun animateTo(target: Float, after: () -> Unit = {}) {
                motion?.cancel()
                motion = scope.launch {
                    Animatable(progress.floatValue).animateTo(target, tween(210)) {
                        progress.floatValue = value
                    }
                    after()
                }
            }
            fun dismiss() {
                if (closing) return
                closing = true
                anchor = null
                animateTo(screen) { latestDismiss() }
            }
            fun begin() {
                if (anchor != null || closing) return
                motion?.cancel()
                anchor = expanded
                progress.floatValue = progress.floatValue.coerceIn(full, screen)
            }
            fun move(delta: Float): Float {
                if (closing || delta == 0f) return 0f
                val current = progress.floatValue
                if ((delta < 0f && current <= full) || (delta > 0f && current >= screen)) return 0f
                begin()
                val old = progress.floatValue
                progress.floatValue = (old + delta).coerceIn(full, screen)
                return progress.floatValue - old
            }
            fun settle(velocity: Float, cancelled: Boolean = false) {
                val startExpanded = anchor ?: return
                anchor = null
                when (settleSummaryAnchor(startExpanded, progress.floatValue, velocity,
                    full, half, screen, flingThreshold, cancelled)) {
                    SourcesAnchor.Hidden -> dismiss()
                    SourcesAnchor.Half -> { expanded = false; animateTo(half) }
                    SourcesAnchor.Expanded -> { expanded = true; animateTo(full) }
                }
            }
            LaunchedEffect(full, half, screen) {
                if (closing) animateTo(screen) { latestDismiss() }
                else animateTo(if (expanded) full else half)
            }
            LaunchedEffect(closeRequested) { if (closeRequested) dismiss() }
            LaunchedEffect(window, density, progress) {
                val dialogWindow = window ?: return@LaunchedEffect
                snapshotFlow {
                    ((screen - progress.floatValue) / (screen - half).coerceAtLeast(1f)).coerceIn(0f, 1f)
                }.collect { fraction ->
                    dialogWindow.updateSummaryBackdrop(fraction, with(density) { 12.dp.roundToPx() })
                }
            }

            val scrollConnection = remember(full, half, screen) {
                object : NestedScrollConnection {
                    // Expand before scrolling; downward movement reaches the sheet only after the child reaches its top.
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                        if (showResize && source == NestedScrollSource.UserInput && available.y < 0f)
                            Offset(0f, move(available.y)) else Offset.Zero
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                        if (source == NestedScrollSource.UserInput && available.y > 0f)
                            Offset(0f, move(available.y)) else Offset.Zero
                    override suspend fun onPreFling(available: Velocity): Velocity {
                        if (anchor == null) return Velocity.Zero
                        val passListFling = available.y < 0f && progress.floatValue <= full
                        settle(available.y)
                        return if (passListFling) Velocity.Zero else Velocity(0f, available.y)
                    }
                }
            }
            Box(Modifier.matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Fechar resumo", onClick = ::dismiss))
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter) {
                Surface(
                    Modifier.offset { IntOffset(0, progress.floatValue.roundToInt()) }
                        .widthIn(max = 640.dp).fillMaxWidth()
                        .height(with(density) { (screen - full).toDp() }),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = colors.panel, contentColor = colors.textStrong,
                ) {
                    // Keep the outer surface stable and measure only the visible content viewport.
                    // Keep the drag owner composed when the sheet is pulled almost offscreen.
                    // The window clips this minimum viewport; no additional content becomes visible.
                    val minViewport = with(density) { 112.dp.toPx() }.coerceAtMost(screen - full)
                    val visiblePx = (screen - progress.floatValue).coerceAtLeast(minViewport)
                    Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top)
                        .height(with(density) { visiblePx.toDp() })
                        .testTag("agent_summary_sheet").semantics { paneTitle = "Resumo" }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 16.dp)) {
                        Column(Modifier.fillMaxWidth().testTag("agent_summary_handle")
                            .semantics {
                                customActions = buildList {
                                    if (showResize) add(CustomAccessibilityAction(
                                        if (expanded) "Recolher resumo" else "Expandir resumo",
                                    ) {
                                        if (!closing) {
                                            anchor = null
                                            expanded = !expanded
                                            animateTo(if (expanded) full else half)
                                        }
                                        true
                                    })
                                    add(CustomAccessibilityAction("Fechar resumo") { dismiss(); true })
                                }
                            }
                            .pointerInput(full, half, screen) {
                                var tracker = VelocityTracker()
                                var fingerTravel = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { tracker = VelocityTracker(); fingerTravel = 0f; begin() },
                                    onDragCancel = { settle(0f, cancelled = true) },
                                    onDragEnd = { settle(tracker.calculateVelocity().y) },
                                ) { change, delta ->
                                    fingerTravel += delta
                                    tracker.addPosition(change.uptimeMillis, Offset(0f, fingerTravel))
                                    change.consume()
                                    move(delta)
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

// Unlike the sources sheet, a continuous summary drag may cross the half anchor.
internal fun settleSummaryAnchor(
    startedExpanded: Boolean, position: Float, velocity: Float,
    full: Float, half: Float, screen: Float, flingThreshold: Float,
    cancelled: Boolean = false,
): SourcesAnchor {
    if (startedExpanded && !cancelled && position > half) {
        if (velocity <= -flingThreshold) return SourcesAnchor.Half
        return settleSourcesAnchor(false, position - half, velocity, half - full,
            screen - half, flingThreshold)
    }
    return settleSourcesAnchor(startedExpanded, position - if (startedExpanded) full else half,
        velocity, half - full, screen - half, flingThreshold, cancelled)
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
