package com.example.fcc.agent

internal fun diffChangedRange(a: List<String>, b: List<String>, base: Int): List<AgentDiffLine> {
    val width = b.size + 1
    val lcs = IntArray((a.size + 1) * width)
    for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
        lcs[i * width + j] = if (a[i] == b[j]) 1 + lcs[(i + 1) * width + j + 1]
        else maxOf(lcs[(i + 1) * width + j], lcs[i * width + j + 1])
    }
    var i = 0
    var j = 0
    return buildList {
        while (i < a.size || j < b.size) {
            when {
                i < a.size && j < b.size && a[i] == b[j] -> {
                    add(AgentDiffLine(AgentDiffKind.CONTEXT, base + i + 1, base + j + 1, a[i]))
                    i++; j++
                }
                i < a.size && (j == b.size || lcs[(i + 1) * width + j] >= lcs[i * width + j + 1]) -> {
                    add(AgentDiffLine(AgentDiffKind.REMOVE, oldLine = base + i + 1, text = a[i]))
                    i++
                }
                else -> {
                    add(AgentDiffLine(AgentDiffKind.ADD, newLine = base + j + 1, text = b[j]))
                    j++
                }
            }
        }
    }
}

internal fun keepDiffContext(lines: List<AgentDiffLine>): List<AgentDiffLine> {
    val visible = BooleanArray(lines.size)
    lines.indices.filter { lines[it].kind != AgentDiffKind.CONTEXT }.forEach { i ->
        for (j in maxOf(0, i - 2)..minOf(lines.lastIndex, i + 2)) visible[j] = true
    }
    return buildList {
        var gap = false
        for (i in lines.indices) {
            if (visible[i]) {
                if (gap && isNotEmpty()) add(AgentDiffLine(AgentDiffKind.GAP))
                add(lines[i]); gap = false
            } else gap = true
        }
    }
}
