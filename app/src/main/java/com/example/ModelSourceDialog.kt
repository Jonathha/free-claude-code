package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.LocalFccColors

internal interface OpenCodeEntry {
    suspend fun firstLaunch(): Boolean
    fun bindHistory(owner: com.example.fcc.ui.FccViewModel): () -> Unit
    fun destination(context: Context): Intent
}

@Composable
internal fun ModelSourceDialog(onDismiss: () -> Unit, application: () -> Unit, openCode: () -> Unit) {
    val colors = LocalFccColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = colors.panel) {
            Column {
                Text("Modelos personalizados do aplicativo",
                    Modifier.fillMaxWidth().clickable(onClick = application).padding(18.dp), color = colors.textStrong)
                HorizontalDivider(color = colors.line)
                Text("Modelos personalizados do OpenCode",
                    Modifier.fillMaxWidth().clickable(onClick = openCode).padding(18.dp), color = colors.textStrong)
            }
        }
    }
}
