package com.example.fcc.agent

/** Exact, non-overlapping replacement; never guesses at a missing or ambiguous match. */
internal fun replaceExactFileText(text: String, old: String, replacement: String, all: Boolean): String {
    require(old.isNotEmpty()) { "old_string não pode ser vazio." }
    var count = 0
    var cursor = 0
    while (true) {
        val index = text.indexOf(old, cursor)
        if (index < 0) break
        count++
        cursor = index + old.length
    }
    require(count > 0) { "Trecho não encontrado. Leia o arquivo novamente." }
    require(all || count == 1) { "Trecho ambíguo ($count ocorrências). Inclua mais contexto." }
    return if (all) text.replace(old, replacement) else text.replaceFirst(old, replacement)
}

internal fun exactEditWithLineEndings(text: String, old: String, replacement: String, all: Boolean): String {
    if (text.contains("\r\n") && !text.replace("\r\n", "").contains('\n') && !old.contains('\r')) {
        return replaceExactFileText(text, old.replace("\n", "\r\n"),
            replacement.replace("\r\n", "\n").replace("\n", "\r\n"), all)
    }
    return replaceExactFileText(text, old, replacement, all)
}
