package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun DeepSeekAccountCard(
    deepSeekConnected: Boolean,
    label: String,
    onChooseDeepSeek: () -> Unit,
    onDisconnectDeepSeek: () -> Unit,
) {
    val colors = LocalFccColors.current
    val borderColor by animateColorAsState(
        targetValue = if (deepSeekConnected) colors.info.copy(alpha = 0.6f) else colors.lineStrong,
        animationSpec = tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing),
        label = "deepseek_card_border",
    )
    // Surface(onClick) clips the ripple to the rounded card instead of a square behind it.
    Surface(
        onClick = onChooseDeepSeek,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connect_deepseek_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DeepSeek (Web)",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textStrong,
                    )
                    AnimatedContent(
                        targetState = deepSeekConnected,
                        transitionSpec = {
                            fadeIn(tween(ConnectCardMotionMillis)) togetherWith fadeOut(tween(ConnectCardMotionMillis / 2)) using
                                SizeTransform { _, _ -> tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing) }
                        },
                        label = "deepseek_card_status",
                    ) { connected ->
                        Text(
                            text = if (connected) {
                                "Conectado${label.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}"
                            } else {
                                "Entre no DeepSeek Web pelo proxy em 2º plano"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (connected) colors.info else colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = deepSeekConnected,
                    enter = fadeIn(tween(ConnectCardMotionMillis)) + scaleIn(tween(ConnectCardMotionMillis), initialScale = 0.6f),
                    exit = fadeOut(tween(ConnectCardMotionMillis / 2)) + scaleOut(tween(ConnectCardMotionMillis / 2), targetScale = 0.6f),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Conectado",
                        tint = colors.info,
                    )
                }
            }
            Row {
                Button(
                    onClick = onChooseDeepSeek,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_deepseek_button"),
                ) {
                    Text(if (deepSeekConnected) "Reconectar DeepSeek" else "Entrar no DeepSeek")
                }
                // The main button's weight absorbs the width change, so it glides instead of snapping.
                AnimatedVisibility(
                    visible = deepSeekConnected,
                    enter = fadeIn(tween(ConnectCardMotionMillis)) +
                        expandHorizontally(tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ConnectCardMotionMillis / 2)) +
                        shrinkHorizontally(tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing)),
                ) {
                    OutlinedButton(
                        onClick = onDisconnectDeepSeek,
                        modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp),
                    ) {
                        Text("Sair")
                    }
                }
            }
        }
    }
}
