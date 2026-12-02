package com.example.fcc.terminal

internal fun tokenizeCommand(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote: Char? = null
        for (ch in input) {
            when {
                inQuote != null -> if (ch == inQuote) inQuote = null else cur.append(ch)
                ch == '\'' || ch == '"' -> inQuote = ch
                ch.isWhitespace() -> if (cur.isNotEmpty()) {
                    tokens += cur.toString()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) tokens += cur.toString()
        return tokens
}
