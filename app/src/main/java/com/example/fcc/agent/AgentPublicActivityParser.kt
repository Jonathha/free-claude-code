package com.example.fcc.agent

internal class AgentPublicActivityParser {
    private val pending = StringBuilder()
    private val lineHead = StringBuilder()
    private var lineStart = true
    private var fence: String? = null
    private var longLine = false

    fun accept(chunk: String, onText: (String) -> Unit, onActivity: (String) -> Unit) {
        val output = StringBuilder()
        fun flushText() { if (output.isNotEmpty()) { onText(output.toString()); output.clear() } }
        for (char in chunk) {
            if (pending.isNotEmpty() || (lineStart && fence == null && char == '[')) {
                pending.append(char)
                val value = pending.toString()
                if (char == '\n') {
                    val title = activityTitle(value.removeSuffix("\n").removeSuffix("\r"))
                    if (title == null) output.append(value) else { flushText(); onActivity(title) }
                    pending.clear()
                } else if (value.length > MAX_LENGTH || (!PREFIX.startsWith(value) && !value.startsWith(PREFIX))) {
                    output.append(value)
                    pending.clear()
                }
            } else output.append(char)
            if (char == '\n') {
                updateFence()
                lineHead.clear()
                longLine = false
                lineStart = true
            } else {
                if (lineHead.length < MAX_LENGTH) lineHead.append(char) else longLine = true
                lineStart = false
            }
        }
        flushText()
    }

    fun finish(onText: (String) -> Unit, onActivity: (String) -> Unit) {
        if (pending.isNotEmpty()) {
            val value = pending.toString()
            val title = activityTitle(value.removeSuffix("\r"))
            if (title == null) onText(value) else onActivity(title)
        }
        pending.clear()
        lineHead.clear()
        longLine = false
        lineStart = true
        fence = null
    }

    private fun updateFence() {
        val match = FENCE.find(lineHead.toString()) ?: return
        val marker = match.groupValues[1]
        val current = fence
        if (current == null) fence = marker
        else if (!longLine && marker.first() == current.first() && marker.length >= current.length && match.groupValues[2].isBlank()) fence = null
    }

    private fun activityTitle(line: String): String? {
        if (!line.startsWith(PREFIX) || !line.endsWith("]]")) return null
        return line.removePrefix(PREFIX).removeSuffix("]]").trim().takeIf {
            it.length in 1..140 && it.none { c -> c == '[' || c == ']' || c.isISOControl() }
        }
    }

    private companion object {
        const val PREFIX = "[[FCC_ACTIVITY:"
        const val MAX_LENGTH = 256
        val FENCE = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
    }
}
