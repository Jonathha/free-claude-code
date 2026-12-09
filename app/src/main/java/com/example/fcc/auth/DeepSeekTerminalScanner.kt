package com.example.fcc.auth

/** Retém marcadores de ferramenta antes que apareçam na conversa. */
internal class DeepSeekTerminalScanner(private val maxFrameLength: Int, private val historyOnly: Boolean = false) {
    private val opening = "<fcc-terminal:"
    private val closing = "</fcc-terminal>"
    private val taggedClosing = Regex("""</fcc-terminal:[A-Za-z0-9-]{1,128}>$""", RegexOption.IGNORE_CASE)
    private val closingRoot = "</fcc-terminal"
    private val historyDsmlClosing = Regex("""</(?:｜｜DSML｜｜|\|\|DSML\|\||\|DSML\|)[ \t]*calls[ \t]*>$""")
    private val prefix = StringBuilder()
    private val frame = StringBuilder()
    private val tail = StringBuilder()
    private var collecting = false
    private var collectingDsml = false
    private var discarding = false
    private var malformedPrefix = false
    private var afterFrameOnLine = false
    private var fenced = false
    private var ticks = 0
    private var lineWhitespace = true
    var completedFrame: String? = null
        private set
    var invalidFrame = false
        private set
    internal val hasFrameState: Boolean
        get() = invalidFrame || completedFrame != null || collecting || collectingDsml ||
            discarding || malformedPrefix || prefix.isNotEmpty()

    fun accept(chunk: String): String = buildString {
        for (char in chunk) {
            when {
                collectingDsml -> {
                    if (historyOnly) {
                        // A restored message may contain several tool turns and a later public answer.
                        tail.append(char)
                        if (tail.length > 160) tail.deleteCharAt(0)
                        if (char == '>' && historyDsmlClosing.containsMatchIn(tail)) {
                            collectingDsml = false
                            frame.clear()
                            tail.clear()
                            afterFrameOnLine = true
                        }
                    } else if (!invalidFrame && frame.length < maxFrameLength) frame.append(char)
                    else { invalidFrame = true; frame.clear() }
                }
                malformedPrefix -> {
                    if (char == '>' || char == '\n') {
                        malformedPrefix = false
                        if (char == '\n') { append(char); lineWhitespace = true }
                    }
                }
                discarding -> {
                    tail.append(char)
                    if (tail.length > 160) tail.deleteCharAt(0)
                    if (tail.endsWith(closing, ignoreCase = true) ||
                        (char == '>' && taggedClosing.containsMatchIn(tail))) {
                        discarding = false
                        tail.clear()
                        afterFrameOnLine = true
                    }
                }
                collecting -> {
                    frame.append(char)
                    if (frame.endsWith(closing, ignoreCase = true) ||
                        (char == '>' && taggedClosing.containsMatchIn(frame.takeLast(160)))
                    ) {
                        if (completedFrame == null && !invalidFrame) completedFrame = frame.toString()
                        else invalidFrame = true
                        frame.clear()
                        collecting = false
                        afterFrameOnLine = true
                    } else if (frame.length > maxFrameLength) {
                        invalidFrame = true
                        frame.clear()
                        collecting = false
                        discarding = true
                    }
                }
                afterFrameOnLine -> {
                    if (char == '\n') {
                        append(char)
                        afterFrameOnLine = false
                        lineWhitespace = true
                    } else if (char != ' ' && char != '\t' && char != '\r') invalidFrame = true
                }
                prefix.isNotEmpty() -> {
                    prefix.append(char)
                    val value = prefix.toString()
                    if (opening.equals(value, ignoreCase = true)) {
                        collecting = true
                        frame.append(prefix)
                        prefix.clear()
                    } else if (DeepSeekDsmlFrame.isMarker(value)) {
                        collectingDsml = true
                        if (completedFrame != null || prefix.length > maxFrameLength) invalidFrame = true
                        if (!invalidFrame) frame.append(prefix)
                        prefix.clear()
                    } else if (value.startsWith(closingRoot, ignoreCase = true) && char == '>') {
                        invalidFrame = true
                        afterFrameOnLine = true
                        prefix.clear()
                    } else if (!opening.startsWith(value, ignoreCase = true) &&
                        !closingRoot.startsWith(value, ignoreCase = true) &&
                        !(value.startsWith(closingRoot, ignoreCase = true) && value.length < 160 && char != '\n') &&
                        !DeepSeekDsmlFrame.couldStart(value)
                    ) {
                        if (value.startsWith("<fcc-terminal", ignoreCase = true)) {
                            // An invalid opening must hide its payload as well as its tag.
                            invalidFrame = true
                            discarding = true
                            tail.clear()
                        } else if (value.startsWith("<fcc-", ignoreCase = true) ||
                            value.startsWith(closingRoot, ignoreCase = true)) {
                            invalidFrame = true
                            malformedPrefix = prefix.lastOrNull() != '>' && prefix.lastOrNull() != '\n'
                            if (prefix.lastOrNull() == '\n') append('\n')
                        } else append(prefix)
                        lineWhitespace = prefix.lastOrNull() == '\n'
                        ticks = 0
                        prefix.clear()
                    }
                }
                char == '<' && lineWhitespace && !fenced -> prefix.append(char)
                else -> {
                    append(char)
                    if (char == '\n') { lineWhitespace = true; ticks = 0 }
                    else if (lineWhitespace && char == '`') {
                        if (++ticks == 3) { fenced = !fenced; lineWhitespace = false }
                    } else if (ticks > 0 || (char != ' ' && char != '\t' && char != '\r')) {
                        lineWhitespace = false
                        ticks = 0
                    }
                }
            }
        }
    }

    fun finish(): String {
        if (collectingDsml) {
            if (!historyOnly && !invalidFrame && completedFrame == null) completedFrame = frame.toString().trimEnd()
            else invalidFrame = true
            collectingDsml = false
        }
        if (collecting || discarding || prefix.startsWith("<fcc", ignoreCase = true) ||
            prefix.startsWith("</fcc", ignoreCase = true) ||
            DeepSeekDsmlFrame.isPartialMarker(prefix.toString())
        ) invalidFrame = true
        val visibleTail = if (invalidFrame) "" else prefix.toString()
        frame.clear()
        prefix.clear()
        return visibleTail
    }
}
