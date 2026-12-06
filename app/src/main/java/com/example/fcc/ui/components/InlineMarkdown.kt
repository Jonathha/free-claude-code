package com.example.fcc.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString

internal fun buildInlineMarkdownString(
    raw: String,
    codeBg: Color,
    codeFg: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        val next = appendInlineCode(raw, i, codeBg, codeFg)
            ?: appendInlineBold(raw, i, codeFg)
            ?: appendInlineItalic(raw, i)
        if (next != null) {
            i = next
            continue
        }
        append(raw[i])
        i++
    }
}
