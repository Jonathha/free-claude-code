package com.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(end = 10.dp),
    ) {
        if (hasMessages) {
            TopBarNewChatButton(onClick = onNewChat)
        }
        StatusPill(
            label = accountLabel,
            tone = accountTone,
            modifier = Modifier
                .clickable { onOpenConnect() }
                .testTag("topbar_connect_button"),
        )
    }
}
