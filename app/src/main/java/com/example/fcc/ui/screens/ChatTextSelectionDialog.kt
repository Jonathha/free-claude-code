package com.example.fcc.ui.screens

import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatTextSelectionDialog(text: String, onDismiss: () -> Unit) {
    val colors = LocalFccColors.current
    val displayText = remember(text) { textFromFirstContentLine(text) }
    val density = LocalDensity.current
    val horizontalPadding = with(density) { 18.dp.roundToPx() }
    val topPadding = with(density) { 8.dp.roundToPx() }
    val bottomPadding = with(density) { 28.dp.roundToPx() }
    val foreground = colors.textStrong.toArgb()
    val background = colors.bg.toArgb()
    val highlight = colors.accent.copy(alpha = 0.35f).toArgb()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(colors.bg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().heightIn(min = 56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Selecionar texto",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textStrong,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 56.dp).semantics { heading() },
                )
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar", tint = colors.textStrong)
                }
            }
            // Render the actual message directly; no WebView, URL or document loading is involved.
            // A native selectable TextView keeps Android's selection handles and copy action.
            AndroidView(
                modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
                factory = { context ->
                    ScrollView(context).apply {
                        isFillViewport = true
                        isHorizontalScrollBarEnabled = false
                        addView(
                            TextView(context).apply {
                                gravity = Gravity.TOP or Gravity.START
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                                setLineSpacing(0f, 1.3f)
                                setTextIsSelectable(true)
                                isSaveEnabled = false
                            },
                            FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
                        )
                    }
                },
                update = { scroll ->
                    scroll.setBackgroundColor(background)
                    val body = scroll.getChildAt(0) as TextView
                    body.setTextColor(foreground)
                    body.highlightColor = highlight
                    body.setPadding(horizontalPadding, topPadding, horizontalPadding, bottomPadding)
                    // Do not reset active selection or scroll when the dialog recomposes.
                    if (!TextUtils.equals(body.text, displayText)) body.text = displayText
                },
            )
        }
    }
}
