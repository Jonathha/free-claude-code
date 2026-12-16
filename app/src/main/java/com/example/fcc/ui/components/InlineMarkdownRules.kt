package com.example.fcc.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily

internal fun AnnotatedString.Builder.appendInlineCode(
    raw: String,
    i: Int,
    codeBg: Color,
    codeFg: Color,
): Int? {
    if (raw[i] != '`') return null
    val close = raw.indexOf('`', i + 1)
    if (close > i) {
        val token = raw.substring(i + 1, close)
        pushStyle(
            SpanStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.5.sp,
                background = codeBg,
                color = codeFg,
            )
        )
        append(" $token ")
        pop()
        return close + 1
    }
    append(raw[i])
    return i + 1
}

internal fun AnnotatedString.Builder.appendInlineBold(raw: String, i: Int, strongFg: Color = Color.Unspecified): Int? {
    if (!raw.startsWith("**", i)) return null
    val close = raw.indexOf("**", i + 2)
    if (close > i + 1) {
        val inner = raw.substring(i + 2, close)
        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Normal, color = strongFg))
        append(inner)
        pop()
        return close + 2
    }
    append("**")
    return i + 2
}
