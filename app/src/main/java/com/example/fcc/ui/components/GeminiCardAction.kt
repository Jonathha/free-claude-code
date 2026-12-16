package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun GeminiCardAction(geminiConnected: Boolean, onChooseGemini: () -> Unit) {
    val colors = LocalFccColors.current
    Button(
        onClick = onChooseGemini,
        colors = ButtonDefaults.buttonColors(containerColor = colors.info),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("connect_gemini_button"),
    ) {
        Text(if (geminiConnected) "Trocar conta Gemini" else "Entrar no Gemini")
    }
}
