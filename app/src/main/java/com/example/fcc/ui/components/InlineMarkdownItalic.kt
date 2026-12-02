package com.example.fcc.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle

internal fun AnnotatedString.Builder.appendInlineItalic(raw: String, i: Int): Int? {
    val len = raw.length
    if (raw[i] != '*' || i + 1 >= len || raw[i + 1] == ' ') return null
    val close = raw.indexOf('*', i + 1)
    if (close > i + 1 && raw[close - 1] != ' ') {
        val inner = raw.substring(i + 1, close)
        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
        append(inner)
        pop()
        return close + 1
    }
    append(raw[i])
    return i + 1
}
