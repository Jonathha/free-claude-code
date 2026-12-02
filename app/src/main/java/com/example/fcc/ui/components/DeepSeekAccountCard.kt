package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChooseDeepSeek)
            .testTag("connect_deepseek_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(
            1.dp,
            if (deepSeekConnected) colors.info.copy(alpha = 0.6f) else colors.lineStrong,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.infoBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = colors.info,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DeepSeek (Web)",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textStrong,
                    )
                    Text(
                        text = if (deepSeekConnected) {
                            "Conectado${label.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}"
                        } else {
                            "Entre no DeepSeek Web pelo proxy em 2º plano"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (deepSeekConnected) colors.info else colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (deepSeekConnected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Conectado",
                        tint = colors.info,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                if (deepSeekConnected) {
                    OutlinedButton(
                        onClick = onDisconnectDeepSeek,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Sair")
                    }
                }
            }
        }
    }
}
