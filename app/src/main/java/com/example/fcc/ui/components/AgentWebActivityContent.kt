package com.example.fcc.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentWebActivityContent(activity: AgentWebActivity, rawResult: String) {
    val colors = LocalFccColors.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showRaw by remember(activity) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Solicitação", style = MaterialTheme.typography.titleSmall, color = colors.muted)
        Text(activity.request, style = MaterialTheme.typography.bodyLarge, color = colors.textStrong)
        Text("Resposta", style = MaterialTheme.typography.titleSmall, color = colors.muted)
        if (activity.sources.isEmpty()) Text("Nenhum resultado encontrado.", color = colors.muted)
        activity.sources.forEach { source ->
            Column(Modifier.fillMaxWidth().then(if (activity.isSearch) Modifier.clickable {
                runCatching { uriHandler.openUri(source.url) }
            } else Modifier), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(source.title, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (activity.isSearch) FontWeight.Normal else FontWeight.SemiBold,
                    color = colors.textStrong)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Reuse the source icon component for public search results only.
                    if (activity.isSearch) ChatSourceIcon(source.host)
                    else Icon(Icons.Outlined.Language, contentDescription = null,
                        tint = colors.muted, modifier = Modifier.size(16.dp))
                    Text(source.host, color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (activity.isSearch) HorizontalDivider(color = colors.lineStrong)
            else {
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(source.url)) },
                    modifier = Modifier.fillMaxWidth(), shape = CircleShape,
                    border = BorderStroke(1.dp, colors.lineStrong)) { Text("Copiar link", color = colors.textStrong) }
                OutlinedButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, source.url)
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartilhar link"))
                }, modifier = Modifier.fillMaxWidth(), shape = CircleShape,
                    border = BorderStroke(1.dp, colors.lineStrong)) { Text("Compartilhar", color = colors.textStrong) }
                Button(onClick = { runCatching { uriHandler.openUri(source.url) } },
                    modifier = Modifier.fillMaxWidth(), shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.textStrong, contentColor = colors.panel)) {
                    Text("Visitar link")
                }
            }
        }
        TextButton(onClick = { showRaw = !showRaw }) { Text(if (showRaw) "Ocultar detalhes" else "Ver detalhes") }
        if (showRaw) AgentDetailText("Conteúdo retornado", rawResult)
    }
}
