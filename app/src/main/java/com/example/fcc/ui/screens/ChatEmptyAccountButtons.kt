package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatEmptyAccountButtons(onOpenConnect: (ConnectInitialTarget) -> Unit) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { onOpenConnect(ConnectInitialTarget.CHATGPT) },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("empty_connect_chatgpt"),
        ) {
            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("ChatGPT", maxLines = 1)
        }
        Button(
            onClick = { onOpenConnect(ConnectInitialTarget.GEMINI) },
            colors = ButtonDefaults.buttonColors(containerColor = colors.info),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("empty_connect_gemini"),
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gemini", maxLines = 1)
        }
    }
}
