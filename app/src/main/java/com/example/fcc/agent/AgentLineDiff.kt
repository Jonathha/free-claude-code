package com.example.fcc.agent

internal fun buildFileDiff(path: String, before: String, after: String): AgentFileDiff {
    val old = diffLines(before)
    val new = diffLines(after)
    var prefix = 0
    while (prefix < minOf(old.size, new.size) && old[prefix] == new[prefix]) prefix++
    var suffix = 0
    while (suffix < minOf(old.size, new.size) - prefix &&
        old[old.lastIndex - suffix] == new[new.lastIndex - suffix]) suffix++
    val a = old.subList(prefix, old.size - suffix)
    val b = new.subList(prefix, new.size - suffix)
    if (a.isEmpty() && b.isEmpty()) return AgentFileDiff(path, 0, 0, emptyList(),
        note = if (before == after) "" else "Alteração nos finais de linha.")

    if ((a.size.toLong() + 1) * (b.size.toLong() + 1) > 1_000_000L) {
        val lines = a.take(195).mapIndexed { i, s -> AgentDiffLine(AgentDiffKind.REMOVE, oldLine = prefix + i + 1, text = s) } +
            b.take(195).mapIndexed { i, s -> AgentDiffLine(AgentDiffKind.ADD, newLine = prefix + i + 1, text = s) }
        return AgentFileDiff(path, b.size, a.size, lines, truncated = true,
            note = "Intervalo amplo; diferenças apresentadas por bloco.")
    }

    val changes = diffChangedRange(a, b, prefix)
    val leading = (maxOf(0, prefix - 2) until prefix).map {
        AgentDiffLine(AgentDiffKind.CONTEXT, it + 1, it + 1, old[it])
    }
    val trailing = (0 until minOf(2, suffix)).map {
        AgentDiffLine(AgentDiffKind.CONTEXT, old.size - suffix + it + 1, new.size - suffix + it + 1, old[old.size - suffix + it])
    }
    val shown = keepDiffContext(leading + changes + trailing)
    return AgentFileDiff(path, changes.count { it.kind == AgentDiffKind.ADD },
        changes.count { it.kind == AgentDiffKind.REMOVE }, shown.take(400), shown.size > 400)
}

private fun diffLines(text: String): List<String> =
    if (text.isEmpty()) emptyList() else text.split('\n').let { lines ->
        (if (text.endsWith('\n')) lines.dropLast(1) else lines).map { it.removeSuffix("\r") }
    }
