package com.example.fcc.agent

internal class AgentPublicActivityParser(
    pendingFoci: Collection<String> = emptyList(),
    private val allowFocus: (String) -> Boolean = { true },
) {
    private val unresolved = pendingFoci.toMutableSet()
    val pendingPublicFoci: List<String> get() = unresolved.toList()
    private var currentFocus: String? = null
    private var currentFocusHasNote = false
    val hasOpenPendingFocus: Boolean get() = currentFocus?.let { it in unresolved } == true

    private fun emitText(text: String, onText: (String) -> Unit, onWork: (String) -> Unit) {
        if (inWork) {
            if (currentFocus != null && text.isNotBlank()) currentFocusHasNote = true
            onWork(text)
        } else if (isUpdate || unresolved.isEmpty()) {
            if (!isUpdate && text.isNotBlank()) needsContinuation = false
            onText(text)
        } else {
            // A declared pending focus must be resolved before final text is published.
            needsContinuation = true
        }
    }

    private val pending = StringBuilder()
    private val lineHead = StringBuilder()
    private var lineStart = true
    private var fence: String? = null
    private var longLine = false
    private var discardLine = false
    private var discardAfterEnd = false
    var inWork = false
        private set
    var isUpdate = false
        private set
    var hasExplicitFinal = false
        private set
    private var hasActivity = false

    // A plain paragraph after work is provisionally intermediate until an explicit final
    // marker or a confirmed end of the response. This is presentation state, not a retry rule.
    fun isIntermediateText(deepSeek: Boolean): Boolean =
        isUpdate || (deepSeek && (hasWorkProtocol || hasActivity) && !hasExplicitFinal)
    var needsContinuation = false
        private set
    var hasWorkProtocol = pendingFoci.isNotEmpty()
        private set

    fun accept(
        chunk: String, onText: (String) -> Unit, onActivity: (String) -> Unit,
        onUpdate: (String) -> Unit = {}, onDone: () -> Unit = {}, onWork: (String) -> Unit = {},
    ) {
        val output = StringBuilder()
        fun flushText() {
            if (output.isEmpty()) return
            val text = output.toString()
            emitText(text, onText, onWork)
            output.clear()
        }
        for (char in chunk) {
            if (discardAfterEnd) {
                if (char == '\n') discardAfterEnd = false
                else if (char != ' ' && char != '\t' && char != '\r') {
                    discardAfterEnd = false
                    output.append(char)
                }
            } else if (discardLine) {
                if (char == '\n') discardLine = false
            } else if (pending.isNotEmpty() || (lineStart && fence == null && (char == '[' || char == ' ' || char == '\t'))) {
                pending.append(char)
                val value = pending.toString()
                val candidate = value.trimStart(' ', '\t')
                if (candidate.equals(END, ignoreCase = true) || candidate.equals(FINAL, ignoreCase = true) || candidate.equals(PUBLIC_UPDATE, ignoreCase = true)) {
                    flushText()
                    dispatch(candidate, onActivity, onUpdate, onDone) {}
                    pending.clear()
                    discardAfterEnd = true
                    lineHead.clear()
                    longLine = false
                    lineStart = true
                    continue
                } else if (char == '\n') {
                    val line = candidate.removeSuffix("\n").removeSuffix("\r")
                    if (isReserved(line)) {
                        flushText()
                        dispatch(line, onActivity, onUpdate, onDone) { output.append(it).append('\n') }
                    } else output.append(value)
                    pending.clear()
                } else if (value.length > MAX_LENGTH) {
                    if (isReserved(candidate)) {
                        flushText()
                        if (isWorkBegin(candidate)) { inWork = true; isUpdate = false; hasExplicitFinal = false; needsContinuation = true; hasWorkProtocol = true; fence = null }
                        discardLine = true
                    } else output.append(value)
                    pending.clear()
                } else if (!couldBeReserved(candidate)) {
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

    fun finish(
        onText: (String) -> Unit, onActivity: (String) -> Unit,
        onUpdate: (String) -> Unit = {}, onDone: () -> Unit = {}, onWork: (String) -> Unit = {},
    ): Boolean {
        if (pending.isNotEmpty()) {
            val value = pending.toString()
            val line = value.trimStart(' ', '\t').removeSuffix("\r")
            if (isReserved(line)) dispatch(line, onActivity, onUpdate, onDone) { emitText(it, onText, onWork) }
            else if (!line.startsWith("[[FCC_", ignoreCase = true)) {
                emitText(value, onText, onWork)
            }
        }
        pending.clear()
        lineHead.clear()
        longLine = false
        lineStart = true
        fence = null
        discardLine = false
        discardAfterEnd = false
        val incomplete = inWork
        inWork = false
        return incomplete
    }

    private fun dispatch(line: String, onActivity: (String) -> Unit, onUpdate: (String) -> Unit,
                         onDone: () -> Unit, onRemainder: (String) -> Unit) {
        val command = line.trimEnd()
        when {
            command.startsWith(NEXT, ignoreCase = true) -> {
                if (inWork) title(command, NEXT)?.takeIf(allowFocus)?.let { unresolved.add(it) }
            }
            command.startsWith(CREATE, ignoreCase = true) -> title(command, CREATE)?.let {
                hasActivity = true
                if (hasOpenPendingFocus && currentFocus != it) onDone()
                onActivity(it)
                currentFocus = it.takeIf { inWork }
                currentFocusHasNote = false
            }
            command.startsWith(UPDATE, ignoreCase = true) -> title(command, UPDATE)?.let(onUpdate)
            command.equals("[[FCC_ACTIVITY_DONE]]", ignoreCase = true) -> {
                if (inWork && currentFocusHasNote) currentFocus?.let { unresolved.remove(it) }
                onDone()
                currentFocus = null
                currentFocusHasNote = false
            }
            isWorkBegin(command) -> { inWork = true; isUpdate = false; hasExplicitFinal = false; needsContinuation = true; hasWorkProtocol = true; fence = null }
            command.startsWith(END, ignoreCase = true) || command.startsWith(FINAL, ignoreCase = true) ||
                command.startsWith(PUBLIC_UPDATE, ignoreCase = true) -> {
                val marker = when {
                    command.startsWith(END, ignoreCase = true) -> END
                    command.startsWith(FINAL, ignoreCase = true) -> FINAL
                    else -> PUBLIC_UPDATE
                }
                if (inWork) { inWork = false; onDone(); currentFocus = null; currentFocusHasNote = false }
                hasWorkProtocol = true
                isUpdate = marker == PUBLIC_UPDATE
                if (marker == FINAL) hasExplicitFinal = true
                else if (marker == PUBLIC_UPDATE) hasExplicitFinal = false
                // A final marker alone is not an answer; wait for actual visible text.
                if (isUpdate || marker == FINAL) needsContinuation = true
                command.substring(marker.length).trimStart(' ', '\t').takeIf { it.isNotEmpty() }?.let(onRemainder)
            }
        }
    }

    private fun isWorkBegin(value: String): Boolean =
        value.startsWith("[[FCC_WORK_BEGIN", ignoreCase = true) ||
            (value.length >= "[[FCC_WORK_B".length && "[[FCC_WORK_BEGIN".startsWith(value, ignoreCase = true))

    private fun isReserved(value: String) = ROOTS.any { root ->
        value.startsWith(root, ignoreCase = true) ||
            (value.length >= "[[FCC_".length && root.startsWith(value, ignoreCase = true))
    }
    private fun couldBeReserved(value: String) = ROOTS.any {
        it.startsWith(value, ignoreCase = true) || value.startsWith(it, ignoreCase = true)
    }

    private fun updateFence() {
        val match = FENCE.find(lineHead.toString()) ?: return
        val marker = match.groupValues[1]
        val current = fence
        if (current == null) fence = marker
        else if (!longLine && marker.first() == current.first() && marker.length >= current.length && match.groupValues[2].isBlank()) fence = null
    }

    private fun title(line: String, prefix: String): String? {
        if (!line.endsWith("]]")) return null
        return line.substring(prefix.length).removeSuffix("]]").trim().takeIf {
            it.length in 1..140 && it.none { c -> c == '[' || c == ']' || c.isISOControl() }
        }
    }

    private companion object {
        const val CREATE = "[[FCC_ACTIVITY:"
        const val NEXT = "[[FCC_ACTIVITY_NEXT:"
        const val UPDATE = "[[FCC_ACTIVITY_UPDATE:"
        const val END = "[[FCC_WORK_END]]"
        const val FINAL = "[[FCC_FINAL]]"
        const val PUBLIC_UPDATE = "[[FCC_UPDATE]]"
        val ROOTS = listOf("[[FCC_ACTIVITY", "[[FCC_WORK", "[[FCC_FINAL", "[[FCC_UPDATE")
        const val MAX_LENGTH = 256
        val FENCE = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
    }
}
