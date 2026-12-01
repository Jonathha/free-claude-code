package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptAccountCard(
    chatGptConnected: Boolean,
    email: String,
    onChooseChatGpt: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
) {
    val colors = LocalFccColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChooseChatGpt)
            .testTag("connect_chatgpt_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(
            1.dp,
            if (chatGptConnected) colors.accent.copy(alpha = 0.6f) else colors.lineStrong,
        ),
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
