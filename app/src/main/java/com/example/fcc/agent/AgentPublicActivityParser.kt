package com.example.fcc.agent

internal class AgentPublicActivityParser {
    private val pending = StringBuilder()
    private val lineHead = StringBuilder()
    private var lineStart = true
    private var fence: String? = null
    private var longLine = false
    private var discardLine = false
    var inWork = false
        private set

    fun accept(
        chunk: String, onText: (String) -> Unit, onActivity: (String) -> Unit,
        onUpdate: (String) -> Unit = {}, onDone: () -> Unit = {}, onWork: (String) -> Unit = {},
    ) {
        val output = StringBuilder()
        fun flushText() {
            if (output.isEmpty()) return
            (if (inWork) onWork else onText)(output.toString())
            output.clear()
        }
        for (char in chunk) {
            if (discardLine) {
                if (char == '\n') discardLine = false
            } else if (pending.isNotEmpty() || (lineStart && (inWork || fence == null) && char == '[')) {
                pending.append(char)
                val value = pending.toString()
                if (char == '\n') {
                    val line = value.removeSuffix("\n").removeSuffix("\r")
                    if (isReserved(line)) {
                        flushText()
                        dispatch(line, onActivity, onUpdate, onDone)
                    } else output.append(value)
                    pending.clear()
                } else if (value.length > MAX_LENGTH) {
                    if (isReserved(value)) {
                        flushText()
                        if (value.startsWith("[[FCC_WORK_BEGIN")) { inWork = true; fence = null }
                        discardLine = true
                    } else output.append(value)
                    pending.clear()
                } else if (!couldBeReserved(value)) {
                    output.append(value)
                    pending.clear()
                }
            } else output.append(char)
            if (char == '\n') {
                if (!inWork) updateFence()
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

    fun finish(
        onText: (String) -> Unit, onActivity: (String) -> Unit,
        onUpdate: (String) -> Unit = {}, onDone: () -> Unit = {}, onWork: (String) -> Unit = {},
    ): Boolean {
        if (pending.isNotEmpty()) {
            val value = pending.toString()
            val line = value.removeSuffix("\r")
            if (isReserved(line)) dispatch(line, onActivity, onUpdate, onDone)
            else if (!line.startsWith("[[FCC_")) (if (inWork) onWork else onText)(value)
        }
        pending.clear()
        lineHead.clear()
        longLine = false
        lineStart = true
        fence = null
        discardLine = false
        val incomplete = inWork
        inWork = false
        return incomplete
    }

    private fun dispatch(line: String, onActivity: (String) -> Unit, onUpdate: (String) -> Unit, onDone: () -> Unit) {
        when {
            line.startsWith(CREATE) -> title(line, CREATE)?.let(onActivity)
            line.startsWith(UPDATE) -> title(line, UPDATE)?.let(onUpdate)
            line == "[[FCC_ACTIVITY_DONE]]" -> onDone()
            line.startsWith("[[FCC_WORK_BEGIN") -> { inWork = true; fence = null }
            line == "[[FCC_WORK_END]]" -> { if (inWork) { inWork = false; onDone() } }
        }
    }

    private fun isReserved(value: String) = ROOTS.any { value.startsWith(it) }
    private fun couldBeReserved(value: String) = ROOTS.any { it.startsWith(value) || value.startsWith(it) }

    private fun updateFence() {
        val match = FENCE.find(lineHead.toString()) ?: return
        val marker = match.groupValues[1]
        val current = fence
        if (current == null) fence = marker
        else if (!longLine && marker.first() == current.first() && marker.length >= current.length && match.groupValues[2].isBlank()) fence = null
    }

    private fun title(line: String, prefix: String): String? {
        if (!line.endsWith("]]")) return null
        return line.removePrefix(prefix).removeSuffix("]]").trim().takeIf {
            it.length in 1..140 && it.none { c -> c == '[' || c == ']' || c.isISOControl() }
        }
    }

    private companion object {
        const val CREATE = "[[FCC_ACTIVITY:"
        const val UPDATE = "[[FCC_ACTIVITY_UPDATE:"
        val ROOTS = listOf("[[FCC_ACTIVITY", "[[FCC_WORK")
        const val MAX_LENGTH = 256
        val FENCE = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
    }
}
