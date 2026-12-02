package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun GeminiAccountCard(geminiConnected: Boolean, onChooseGemini: () -> Unit) {
    val colors = LocalFccColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChooseGemini)
            .testTag("connect_gemini_card"),
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(
            1.dp,
            if (geminiConnected) colors.info.copy(alpha = 0.6f) else colors.lineStrong,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GeminiCardHeader(geminiConnected = geminiConnected)
            GeminiCardAction(geminiConnected = geminiConnected, onChooseGemini = onChooseGemini)
        }
    }
}
