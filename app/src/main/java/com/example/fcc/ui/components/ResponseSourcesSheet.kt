package com.example.fcc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.fcc.agent.ResearchSource
import com.example.ui.theme.LocalFccColors
import java.net.URI
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun ResearchSource.iconHost(): String = publisherHost ?: runCatching { URI(url).host.orEmpty() }
    .getOrDefault("").removePrefix("www.")

@Composable
internal fun ResponseSourcesButton(
    sources: List<ResearchSource>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sources.isEmpty()) return
    val colors = LocalFccColors.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val halo by animateColorAsState(
        if (pressed) colors.lineStrong else Color.Transparent, tween(150), label = "sources_press_ring",
    )
    val fill by animateColorAsState(
        if (pressed) colors.lineStrong.copy(alpha = .32f) else Color.Transparent,
        tween(150), label = "sources_press_fill",
    )
    val hosts = remember(sources) { sources.asSequence().map { it.iconHost() }.filter { it.isNotEmpty() }.distinct().take(3).toList() }
    Row(
        modifier.clip(CircleShape).background(fill).border(1.dp, halo, CircleShape)
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp).testTag("response_sources_button"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hosts.isNotEmpty()) {
            Box(Modifier.width((16 + (hosts.size - 1) * 10).dp).height(16.dp)) {
                hosts.forEachIndexed { i, host ->
                    Box(Modifier.offset(x = (i * 10).dp).size(16.dp).clip(CircleShape)
                        .background(colors.panel).padding(1.dp)) {
                        ChatSourceIcon(host)
                    }
                }
            }
        }
        Text(
            if (sources.size == 1) "1 fonte" else "${sources.size} fontes",
            color = colors.muted, fontSize = 12.sp, maxLines = 1,
        )
    }
}

@Composable
internal fun ResponseSourcesSheet(
    sources: List<ResearchSource>,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalFccColors.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false,
            dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.apply {
                setDimAmount(0f)
                setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                statusBarColor = android.graphics.Color.TRANSPARENT
                navigationBarColor = android.graphics.Color.TRANSPARENT
                if (android.os.Build.VERSION.SDK_INT >= 29) isNavigationBarContrastEnforced = false
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val topInset = WindowInsets.safeDrawing.getTop(density).toFloat()
            val screen = with(density) { maxHeight.toPx() }
            val full = (topInset + with(density) { 12.dp.toPx() }).coerceAtMost(screen - 1f).coerceAtLeast(0f)
            val half = (screen * .51f).coerceAtLeast(full)
            val flingThreshold = with(density) { 420.dp.toPx() }
            val progress = remember(full, half, screen) { mutableFloatStateOf(screen) }
            var motion by remember { mutableStateOf<Job?>(null) }
            var anchor by remember(full, half, screen) { mutableStateOf<Boolean?>(null) }
            val open = rememberUpdatedState(onOpenUrl)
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
                progress.floatValue = progress.floatValue.coerceIn(full, half)
            }
            fun move(delta: Float): Float {
                if (closing || delta == 0f) return 0f
                val maxWhenDragging = if (anchor ?: expanded) half else screen
                val current = progress.floatValue
                if ((delta < 0f && current <= full) || (delta > 0f && current >= maxWhenDragging)) return 0f
                begin()
                val old = progress.floatValue
                progress.floatValue = (old + delta).coerceIn(full, maxWhenDragging)
                return progress.floatValue - old
            }
            fun settle(velocity: Float, cancel: Boolean = false) {
                val startExpanded = anchor ?: return
                anchor = null
                val start = if (startExpanded) full else half
                when (settleSourcesAnchor(startExpanded, progress.floatValue - start, velocity,
                    half - full, screen - half, flingThreshold, cancel)) {
                    SourcesAnchor.Hidden -> dismiss()
                    SourcesAnchor.Half -> { expanded = false; animateTo(half) }
                    SourcesAnchor.Expanded -> { expanded = true; animateTo(full) }
                }
            }
            LaunchedEffect(full, half, screen) { animateTo(if (expanded) full else half) }
            BackHandler { dismiss() }

            val scrollConnection = remember(full, half, screen) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                        if (source == NestedScrollSource.UserInput && available.y < 0f)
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
                .graphicsLayer { alpha = (.37f * (screen - progress.floatValue) / (screen - half).coerceAtLeast(1f)).coerceIn(0f, .53f) }
                .background(Color.Black).clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = "Fechar fontes", onClick = ::dismiss,
                ))
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter) {
                Surface(
                    Modifier.offset { IntOffset(0, progress.floatValue.roundToInt()) }
                        .widthIn(max = 640.dp).fillMaxWidth()
                        .height(with(density) { (screen - full).coerceAtLeast(1f).toDp() })
                        .testTag("response_sources_sheet").semantics { paneTitle = "Fontes" },
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = colors.panel, contentColor = colors.textStrong,
                ) {
                    // Keep the outer sheet fixed for finger tracking. Constrain the actual list
                    // viewport to the currently visible height so the last row never scrolls
                    // into an area below the viewport while the sheet is halfway open.
                    val visiblePx = (screen - progress.floatValue).coerceAtLeast(0f)
                    Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top).height(with(density) { visiblePx.toDp() })
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                        Column(
                            Modifier.fillMaxWidth().testTag("response_sources_handle").semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(if (expanded) "Recolher fontes" else "Expandir fontes") {
                                        expanded = !expanded
                                        animateTo(if (expanded) full else half)
                                        true
                                    },
                                    CustomAccessibilityAction("Fechar fontes") { dismiss(); true },
                                )
                            }.pointerInput(full, half, screen) {
                                var tracker = VelocityTracker()
                                var fingerTravel = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { tracker = VelocityTracker(); fingerTravel = 0f; begin() },
                                    onDragCancel = { settle(0f, cancel = true) },
                                    onDragEnd = { settle(tracker.calculateVelocity().y) },
                                ) { change, delta ->
                                    fingerTravel += delta
                                    tracker.addPosition(change.uptimeMillis, Offset(0f, fingerTravel))
                                    change.consume()
                                    move(delta)
                                }
                            }, horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.padding(top = 10.dp, bottom = 10.dp).size(width = 34.dp, height = 4.dp)
                                .clip(CircleShape).background(colors.lineStrong))
                            Text("Fontes", modifier = Modifier.padding(bottom = 12.dp), fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp)
                        }
                        HorizontalDivider(color = colors.lineStrong.copy(alpha = .48f))
                        LazyColumn(
                            Modifier.weight(1f).fillMaxWidth().nestedScroll(scrollConnection)
                                .testTag("response_sources_list"),
                            contentPadding = PaddingValues(bottom = 12.dp),
                        ) {
                            items(sources, key = { it.id }) { source ->
                                ResponseSourceRow(source) { open.value(source.url) }
                                HorizontalDivider(Modifier.padding(horizontal = 18.dp),
                                    color = colors.lineStrong.copy(alpha = .43f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResponseSourceRow(source: ResearchSource, onClick: () -> Unit) {
    val colors = LocalFccColors.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Abrir fonte", onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChatSourceIcon(source.iconHost(), Modifier.padding(top = 2.dp).size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val via = "via Google Notícias".takeIf { runCatching { URI(source.url).host == "news.google.com" }.getOrDefault(false) }
            val byline = listOfNotNull(source.siteName.takeIf { it.isNotBlank() }, via, source.publishedAt?.takeIf { it.isNotBlank() })
                .joinToString(" · ")
            if (byline.isNotBlank()) Text(byline, fontSize = 12.sp, color = colors.muted, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(source.title, color = colors.textStrong, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            source.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = colors.muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
