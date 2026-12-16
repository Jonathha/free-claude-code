package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderAndroidNote(note: String) {
    val colors = LocalFccColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.warnBg,
        border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.4f)),
    ) {
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = colors.warn,
            modifier = Modifier.padding(10.dp),
        )
    }
}
