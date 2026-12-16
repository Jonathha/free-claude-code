package com.example.fcc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeModelPickerDialog(
    config: FccConfig,
    onDismiss: () -> Unit,
    onSelect: (modelRef: String, effort: ReasoningPreference) -> Unit,
) {
    val themeColors = LocalFccColors.current
    val colors = if (themeColors.isDark) themeColors.copy(
        panel = Color(0xFF242424), panelStrong = Color(0xFF313131),
        muted = Color(0xFFB0B0AB), line = Color(0xFF414141),
    ) else themeColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var page by rememberSaveable { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var selected by remember(config.model) { mutableStateOf(config.model) }
    var selectedEffort by remember(config.reasoningPolicy) { mutableStateOf(config.reasoningPolicy) }
    val effort = pickerEffort(selectedEffort)
    val provider = ModelTarget.fromRef(selected).providerId
    val models = remember(config, provider, selected) { pickerModels(config.copy(model = selected), provider) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            try { sheetState.hide() }
            finally {
                if (!sheetState.isVisible) onDismiss()
                else closing = false
            }
        }
    }
    fun choose(model: String, level: ReasoningPreference) {
        if (closing) return
        val actual = if (ModelTarget.fromRef(model).providerId == "deepseek_web")
            "deepseek_web/deepseek-chat" else model
        if (actual == selected && level == selectedEffort) return
        onSelect(actual, level)
        selected = actual
        selectedEffort = level
    }
    CompositionLocalProvider(LocalFccColors provides colors) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            modifier = Modifier.layout { measurable, constraints ->
                val sheet = measurable.measure(constraints)
                val windowHeight = constraints.maxHeight
                val boundedHeight = constraints.hasBoundedHeight
                layout(sheet.width, sheet.height) {
                    // When a page shrinks, an in-flight anchor update can leave the sheet above the bottom.
                    // Correct only that gap, without changing the page or dismissal animations.
                    val correction = if (boundedHeight && !closing &&
                        sheetState.currentValue == SheetValue.Expanded &&
                        sheetState.targetValue == SheetValue.Expanded && sheetState.hasExpandedState
                    ) {
                        val offset = sheetState.requireOffset().roundToInt()
                        (windowHeight - sheet.height - offset).coerceAtLeast(0)
                    } else 0
                    sheet.placeRelative(0, correction)
                }
            },
            sheetState = sheetState,
            sheetMaxWidth = 480.dp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = colors.panel,
            contentColor = colors.textStrong,
            tonalElevation = 0.dp,
            scrimColor = Color.Black.copy(alpha = 0.15f),
            contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal) },
            dragHandle = null,
        ) {
            val safeDrawing = WindowInsets.safeDrawing
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            fun returnToModels() {
                if (page == 3) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
                page = 0
            }
            BackHandler(enabled = page != 0 && !closing) { returnToModels() }
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(220)) { if (forward) it / 5 else -it / 5 } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(220)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(150)))
                        .using(SizeTransform(clip = true) { _, _ -> tween(220) })
                },
                modifier = Modifier.fillMaxWidth().testTag("model_picker_body").layout { measurable, constraints ->
                    // Reserve the top safe area in the height limit, not as sheet padding.
                    val bodyConstraints = if (constraints.hasBoundedHeight) {
                        val available = (constraints.maxHeight - safeDrawing.getTop(this))
                            .coerceAtLeast(constraints.minHeight)
                        val shortWindowCap = (available * 0.94f).toInt()
                        val compactCap = minOf(shortWindowCap, 340.dp.roundToPx())
                        val maxBody = if (page == 3) shortWindowCap
                            else maxOf((available * 0.72f).toInt(), compactCap)
                        constraints.copy(maxHeight = maxBody.coerceAtLeast(constraints.minHeight))
                    } else constraints
                    val child = measurable.measure(bodyConstraints)
                    layout(child.width, child.height) { child.placeRelative(0, 0) }
                },
                label = "model_picker_page",
            ) { current ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    fun active() = current == page && !closing
                    val title = when (current) {
                        1 -> "Esforço"
                        2 -> "Mais modelos"
                        3 -> "Modelo personalizado"
                        else -> "Selecionar modelo"
                    }
                    PickerHeader(title, current != 0) {
                        if (active()) { if (current == 0) close() else returnToModels() }
                    }
                    LazyColumn(
                        Modifier.weight(1f, fill = false).fillMaxWidth()
                            .then(if (active()) Modifier else Modifier.clearAndSetSemantics { }),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        when (current) {
                            1 -> item { PickerEffortPage(effort) { level ->
                                if (active()) { choose(selected, level); page = 0 }
                            } }
                            2 -> PickerOtherModelsPage(config, selected) { model ->
                                if (active()) { choose(model, selectedEffort); page = 0 }
                            }
                            3 -> item { PickerCustomModelPage(provider) { model ->
                                if (active() && provider == "deepseek") {
                                    choose(model, selectedEffort)
                                    returnToModels()
                                }
                            } }
                            else -> PickerMainPage(provider, models, selected, effort,
                                onModel = { if (active()) { choose(it, selectedEffort); close() } },
                                onEffort = { if (active()) page = 1 },
                                onOther = { if (active()) page = 2 }, onCustom = { if (active()) page = 3 })
                        }
                    }
                }
            }
        }
    }
}
