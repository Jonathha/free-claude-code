package com.example.fcc.agent

internal data class AgentTextPage(val body: String, val lastFullLine: Int, val totalLines: Int, val longLine: Boolean)

internal fun readAgentTextPage(text: String, start: Int, end: Int, limit: Int = 15_000): AgentTextPage {
    val out = StringBuilder()
    var total = 0
    var last = start - 1
    var full = false
    var longLine = false
    text.reader().buffered().useLines { lines ->
        for (line in lines) {
            total++
            if (total < start || total > end || full) continue
            val prefix = "$total: "
            if (prefix.length + line.length + 1 > limit) {
                full = true
                longLine = true
                continue
            }
            if (out.length + prefix.length + line.length + 1 > limit) {
                full = true
                continue
            }
            out.append(prefix).append(line).append('\n')
            last = total
        }
    }
    return AgentTextPage(out.toString(), last, total, longLine)
}
