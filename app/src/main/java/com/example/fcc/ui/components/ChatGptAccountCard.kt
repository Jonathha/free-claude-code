package com.example.fcc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

/** Shared timing for connect/disconnect state changes inside the account cards. */
internal const val ConnectCardMotionMillis = 220

@Composable
internal fun ChatGptAccountCard(
    chatGptConnected: Boolean,
    email: String,
    onChooseChatGpt: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
) {
    val colors = LocalFccColors.current
    val borderColor by animateColorAsState(
        targetValue = if (chatGptConnected) colors.accent.copy(alpha = 0.6f) else colors.lineStrong,
        animationSpec = tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing),
        label = "chatgpt_card_border",
    )
    // Surface(onClick) clips the ripple to the rounded card instead of a square behind it.
    Surface(
        onClick = onChooseChatGpt,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connect_chatgpt_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChatGptCardHeader(chatGptConnected = chatGptConnected, email = email)
            ChatGptCardActions(
                chatGptConnected = chatGptConnected,
                onChooseChatGpt = onChooseChatGpt,
                onDisconnectChatGpt = onDisconnectChatGpt,
            )
        }
    }
}
