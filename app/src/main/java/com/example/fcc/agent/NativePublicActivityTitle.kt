package com.example.fcc.agent

internal fun nativePublicActivityTitle(raw: String, complete: Boolean): String {
    val end = if (complete) raw.length else raw.indexOfLast { it == '\n' || it == '.' || it == '!' || it == '?' } + 1
    if (end <= 0) return ""
    val clean = raw.substring(0, end).lineSequence()
        .map { it.trim().replace(Regex("^#{1,6}\\s+|^[-*+]\\s+"), "") }
        .map { it.replace("**", "").replace("__", "").replace("`", "").trim() }
        .filter { it.isNotBlank() && !it.startsWith("[[FCC_", ignoreCase = true) }
        .toList()
    val title = clean.lastOrNull { it.length in 12..140 } ?: clean.lastOrNull().orEmpty()
    if (title.length <= 140) return title
    val prefix = title.take(137)
    val cut = prefix.lastIndexOf(' ').takeIf { it > 60 } ?: prefix.length
    return prefix.take(cut).trimEnd() + "…"
}
