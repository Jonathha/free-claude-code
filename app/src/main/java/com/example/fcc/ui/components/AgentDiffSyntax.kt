package com.example.fcc.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

private val codeTokens = Regex("""//.*$|#.*$|"[^"]*"|'[^']*'|\b(?:val|var|fun|class|object|private|public|internal|return|if|else|when|for|while|import|package|true|false|null|const|def|let|function|async|await|new|try|catch)\b""")

internal fun highlightDiffCode(code: String, dark: Boolean) = buildAnnotatedString {
    append(code)
    val keyword = if (dark) Color(0xFFC19AE6) else Color(0xFF7443A5)
    val string = if (dark) Color(0xFFB7D68C) else Color(0xFF4D752C)
    val comment = if (dark) Color(0xFF8B9295) else Color(0xFF777777)
    for (match in codeTokens.findAll(code)) {
        val value = match.value
        val color = when {
            value.startsWith("//") || value.startsWith("#") -> comment
            value.startsWith("\"") || value.startsWith("'") -> string
            else -> keyword
        }
        addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
    }
}
