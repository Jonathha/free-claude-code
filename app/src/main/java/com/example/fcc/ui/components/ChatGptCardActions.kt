package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptCardActions(
    chatGptConnected: Boolean,
    onChooseChatGpt: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row {
        Button(
            onClick = onChooseChatGpt,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("connect_chatgpt_button"),
        ) {
            Text(if (chatGptConnected) "Reconectar ChatGPT" else "Entrar no ChatGPT")
        }
        // The main button's weight absorbs the width change, so it glides instead of snapping.
        AnimatedVisibility(
            visible = chatGptConnected,
            enter = fadeIn(tween(ConnectCardMotionMillis)) +
                expandHorizontally(tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(ConnectCardMotionMillis / 2)) +
                shrinkHorizontally(tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing)),
        ) {
            OutlinedButton(
                onClick = onDisconnectChatGpt,
                modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp),
            ) {
                Text("Sair")
            }
        }
    }
}
