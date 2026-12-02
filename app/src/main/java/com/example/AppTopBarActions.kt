package com.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone

@Composable
internal fun AppTopBarActions(
    hasMessages: Boolean,
    accountLabel: String,
    accountTone: StatusTone,
    onNewChat: () -> Unit,
    onOpenConnect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(end = 10.dp),
    ) {
        if (hasMessages) {
            TopBarNewChatButton(onClick = onNewChat)
        }
        // Conta conectada fica neutra (sem verde/azul); só avisos e erros mantêm cor.
        val topBarTone = when (accountTone) {
            StatusTone.SUCCESS, StatusTone.INFO -> StatusTone.NEUTRAL
            else -> accountTone
        }
        StatusPill(
            label = accountLabel,
            tone = topBarTone,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onOpenConnect() }
                .testTag("topbar_connect_button"),
        )
    }
}
