package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepIconKind
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.ui.theme.FccArtifactIndigoBg
import com.example.ui.theme.FccArtifactIndigoTint
import com.example.ui.theme.LocalFccColors

/**
 * Discreet inline status bar matching the visual reference:
 *   ••• <current activity> >
 * Tapping opens the "Resumo" timeline bottom sheet without cluttering the chat feed.
 */
@Composable
fun AgentBackgroundStatusBar(
    steps: List<AgentStepRecord>,
    activePhase: AgentPhase,
    activePhaseLabel: String,
    isStreaming: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val running = isStreaming && activePhase != AgentPhase.COMPLETED && activePhase != AgentPhase.FAILED && activePhase != AgentPhase.CANCELLED
    val displayLabel = remember(steps, activePhase, activePhaseLabel, running) {
        if (running) {
            activePhaseLabel.ifBlank {
                steps.lastOrNull { it.status == AgentStepStatus.RUNNING }?.title
                    ?: activePhase.defaultLabel.ifBlank { "Processando tarefa" }
            }
        } else {
            when (steps.size) {
                0 -> activePhaseLabel.ifBlank { "Tarefa local concluída" }
                1 -> steps.first().title
                else -> {
                    val hasPreview = steps.any { it.iconKind == AgentStepIconKind.PREVIEW }
                    if (hasPreview) "Executou ${steps.size} etapas e gerou prévia"
                    else "Executou ${steps.size} etapas locais"
                }
            }
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("agent_status_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (running) {
            PulsingCoralDots()
        }
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = if (running) colors.textStrong.copy(alpha = 0.84f) else colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Ver resumo da execução",
            tint = colors.muted.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
fun PulsingCoralDots(modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    val transition = rememberInfiniteTransition(label = "agent_coral_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dots_wave",
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (idx in 0 until 3) {
            val distance = kotlin.math.abs(phase - idx).coerceAtMost(1.5f)
            val alpha = (1f - (distance / 1.5f) * 0.72f).coerceIn(0.26f, 1f)
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .clip(CircleShape)
                    .background(colors.orange.copy(alpha = alpha)),
            )
        }
    }
}

/**
 * Clickable preview card inside chat feed matching reference artifact card layout.
 */
@Composable
fun PreviewArtifactCard(
    artifact: PreviewArtifactRecord,
    onOpenPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenPreview)
            .testTag("preview_artifact_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FccArtifactIndigoBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = FccArtifactIndigoTint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = artifact.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = colors.textStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Prévia",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Abrir prévia",
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * "Resumo" bottom sheet showing the clean vertical timeline of background agent actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSummaryBottomSheet(
    steps: List<AgentStepRecord>,
    activePhase: AgentPhase,
    activePhaseLabel: String,
    isStreaming: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.panel,
        contentColor = colors.textStrong,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.lineStrong),
            )
        },
        modifier = Modifier.testTag("agent_summary_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            // Sheet header: X | Resumo | spacer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar resumo",
                        tint = colors.textStrong,
                    )
                }
                Text(
                    text = "Resumo",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textStrong,
                )
                Spacer(modifier = Modifier.size(44.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                itemsIndexed(steps, key = { _, item -> item.id }) { idx, step ->
                    val isLastItem = idx == steps.lastIndex && !isStreaming
                    SummaryTimelineRow(
                        step = step,
                        showBottomLine = !isLastItem,
                        highlightLine = isStreaming && idx == steps.lastIndex,
                    )
                }

                if (isStreaming) {
                    item(key = "active_tail") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.width(28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(colors.orange),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = activePhaseLabel.ifBlank { activePhase.defaultLabel.ifBlank { "Pensando" } },
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                color = colors.textStrong,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTimelineRow(
    step: AgentStepRecord,
    showBottomLine: Boolean,
    highlightLine: Boolean,
) {
    val colors = LocalFccColors.current
    var expanded by remember(step.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(enabled = step.detail.isNotBlank()) { expanded = !expanded },
    ) {
        // Timeline rail column
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (step.iconKind == AgentStepIconKind.THINKING) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when (step.status) {
                                AgentStepStatus.RUNNING -> colors.orange
                                AgentStepStatus.ERROR -> colors.error
                                AgentStepStatus.DONE -> colors.muted.copy(alpha = 0.65f)
                            }
                        ),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = colors.panelStrong,
                    border = BorderStroke(
                        1.dp,
                        if (step.status == AgentStepStatus.ERROR) colors.error.copy(alpha = 0.5f) else colors.lineStrong,
                    ),
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForStepKind(step.iconKind),
                            contentDescription = null,
                            tint = when (step.status) {
                                AgentStepStatus.RUNNING -> colors.orange
                                AgentStepStatus.ERROR -> colors.error
                                AgentStepStatus.DONE -> colors.textStrong
                            },
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            if (showBottomLine) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f, fill = true)
                        .padding(vertical = 2.dp)
                        .background(if (highlightLine) colors.orange.copy(alpha = 0.7f) else colors.lineStrong),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Step content column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = if (step.iconKind == AgentStepIconKind.THINKING) FontWeight.Normal else FontWeight.SemiBold,
                    ),
                    color = if (step.status == AgentStepStatus.ERROR) colors.error else colors.textStrong,
                    modifier = Modifier.weight(1f),
                )
                if (step.detail.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (step.detail.isNotBlank()) {
                AnimatedVisibility(visible = expanded || step.iconKind == AgentStepIconKind.PREVIEW) {
                    Text(
                        text = step.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            }
        }
    }
}

private fun iconForStepKind(kind: AgentStepIconKind): ImageVector = when (kind) {
    AgentStepIconKind.THINKING -> Icons.Default.Psychology
    AgentStepIconKind.TERMINAL -> Icons.Default.Terminal
    AgentStepIconKind.FILE -> Icons.Default.FolderOpen
    AgentStepIconKind.SEARCH -> Icons.Default.Search
    AgentStepIconKind.DEVICE -> Icons.Default.PhoneAndroid
    AgentStepIconKind.PREVIEW -> Icons.Default.Description
    AgentStepIconKind.SHIELD -> Icons.Default.Shield
}
