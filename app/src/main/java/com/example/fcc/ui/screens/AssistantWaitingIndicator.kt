package com.example.fcc.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.ExclusiveGeneratingIndicator

@Composable
internal fun AssistantWaitingIndicator(waitingFirstToken: Boolean) {
            AnimatedVisibility(
                visible = waitingFirstToken,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExclusiveGeneratingIndicator()
                }
            }
}
