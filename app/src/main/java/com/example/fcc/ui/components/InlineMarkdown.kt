package com.example.fcc.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.example.ui.theme.FccDarkTextStrong

internal fun buildInlineMarkdownString(
    raw: String,
    codeBg: Color,
    codeFg: Color,
    strongFg: Color = if (codeFg == FccDarkTextStrong) Color.White else codeFg,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        val next = appendInlineCode(raw, i, codeBg, codeFg)
            ?: appendInlineBold(raw, i, strongFg)
            ?: appendInlineItalic(raw, i)
        if (next != null) {
            i = next
            continue
        }
        append(raw[i])
        i++
    }
}
