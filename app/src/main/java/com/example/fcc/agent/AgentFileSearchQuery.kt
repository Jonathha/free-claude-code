package com.example.fcc.agent

import com.google.re2j.Pattern

/** RE2/J avoids catastrophic backtracking, including on Android's ICU runtime. */
internal class SearchQuery(private val literal: String, regex: Boolean) {
    private val pattern = if (regex) Pattern.compile(literal, Pattern.CASE_INSENSITIVE) else null

    fun matches(value: String): Boolean =
        pattern?.matcher(value)?.find() ?: value.contains(literal, ignoreCase = true)
}

/** Filename-only glob, with no regex interpolation or directory traversal. */
internal fun matchesFilenameGlob(name: String, glob: String): Boolean {
    var n = 0
    var g = 0
    var star = -1
    var retry = 0
    while (n < name.length) {
        when {
            g < glob.length && (glob[g] == '?' || glob[g].equals(name[n], ignoreCase = true)) -> {
                n++; g++
            }
            g < glob.length && glob[g] == '*' -> {
                star = g++; retry = n
            }
            star >= 0 -> {
                g = star + 1; n = ++retry
            }
            else -> return false
        }
    }
    while (g < glob.length && glob[g] == '*') g++
    return g == glob.length
}
