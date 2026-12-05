package com.example.fcc.agent

/** Bounds regex work even for patterns with excessive backtracking. */
internal class SearchBudgetExceeded : RuntimeException()

internal class SearchQuery(private val literal: String, regex: Boolean) {
    private val pattern = if (regex) Regex(literal, RegexOption.IGNORE_CASE) else null

    fun matches(value: String): Boolean {
        val compiled = pattern ?: return value.contains(literal, ignoreCase = true)
        val budget = MatchBudget()
        return compiled.containsMatchIn(BoundedText(value, budget))
    }

    private class MatchBudget(var remaining: Int = 100_000)

    private class BoundedText(
        private val text: String, private val budget: MatchBudget,
    ) : CharSequence {
        override val length get() = text.length
        override fun get(index: Int): Char {
            if (--budget.remaining < 0) throw SearchBudgetExceeded()
            return text[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            BoundedText(text.substring(startIndex, endIndex), budget)
        override fun toString(): String = text
    }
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
