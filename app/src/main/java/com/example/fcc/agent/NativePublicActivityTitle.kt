package com.example.fcc.agent

private val NATIVE_HEADING = Regex("^#{1,6}\\s+(.+?)\\s*#*$")
private val NATIVE_BOLD_HEADING = Regex("^\\*\\*([^*]+)\\*\\*$")
private val NATIVE_FENCE = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")

// Only explicit headings in a provider-designated public summary identify distinct foci.
internal fun nativePublicActivityHeadings(raw: String, complete: Boolean): List<String> {
    val end = if (complete) raw.length else raw.lastIndexOf('\n') + 1
    if (end <= 0) return emptyList()
    var fence: String? = null
    return raw.substring(0, end).lineSequence().mapNotNull { line ->
        val text = line.trim()
        val match = NATIVE_FENCE.matchEntire(line)
        if (match != null) {
            val marker = match.groupValues[1]
            val current = fence
            if (current == null) fence = marker
            else if (current.first() == marker.first() && marker.length >= current.length && match.groupValues[2].isBlank()) fence = null
            return@mapNotNull null
        }
        if (fence != null) return@mapNotNull null
        val heading = NATIVE_HEADING.matchEntire(text)?.groupValues?.get(1)
            ?: NATIVE_BOLD_HEADING.matchEntire(text)?.groupValues?.get(1)
        heading?.trim()?.takeIf { it.length in 1..140 && it.none { c -> c == '[' || c == ']' || c.isISOControl() } }
    }.toList()
}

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
