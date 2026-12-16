package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChooseAccountContent(
    config: FccConfig,
    onChooseChatGpt: () -> Unit,
    onChooseDeepSeek: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
    onDisconnectDeepSeek: () -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val deepSeekConnected = config.deepseekWebToken.isNotBlank()

    Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ConnectSheetHeader(onClose = onClose)

        ChatGptAccountCard(
            chatGptConnected = chatGptConnected,
            email = config.openaiEmail,
            onChooseChatGpt = onChooseChatGpt,
            onDisconnectChatGpt = onDisconnectChatGpt,
        )

        DeepSeekAccountCard(
            deepSeekConnected = deepSeekConnected,
            label = config.deepseekWebLabel,
            onChooseDeepSeek = onChooseDeepSeek,
            onDisconnectDeepSeek = onDisconnectDeepSeek,
        )

        HorizontalDivider(color = colors.line)

        TextButton(
            onClick = onOpenAdvancedProviders,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Outros 59 provedores / Chaves manuais (Groq, NIM...)")
        }
    }
}
