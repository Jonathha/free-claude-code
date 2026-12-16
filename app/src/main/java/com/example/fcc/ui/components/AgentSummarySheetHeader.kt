package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentSummarySheetHeader(title: String, onDismiss: () -> Unit, onBack: (() -> Unit)? = null) {
    val colors = LocalFccColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack ?: onDismiss, modifier = Modifier.size(44.dp)) {
            Icon(if (onBack == null) Icons.Default.Close else Icons.Default.ArrowBack,
                if (onBack == null) "Fechar resumo" else "Voltar ao resumo", tint = colors.textStrong)
        }
        Text(title.ifBlank { "Resumo" }, style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = colors.textStrong, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(44.dp))
    }
}
