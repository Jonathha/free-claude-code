package com.example.fcc.auth

/** Retém marcadores de ferramenta antes que apareçam na conversa. */
internal class DeepSeekTerminalScanner(private val maxFrameLength: Int) {
    private val opening = "<fcc-terminal:"
    private val closing = "</fcc-terminal>"
    private val taggedClosing = Regex("""</fcc-terminal:[A-Za-z0-9-]{1,128}>$""")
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
                    if (!invalidFrame && frame.length < maxFrameLength) frame.append(char)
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
                    if (tail.length > closing.length) tail.deleteCharAt(0)
                    if (tail.toString() == closing) { discarding = false; tail.clear() }
                }
                collecting -> {
                    frame.append(char)
                    if (frame.endsWith(closing) ||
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
                    if (opening == prefix.toString()) {
                        collecting = true
                        frame.append(prefix)
                        prefix.clear()
                    } else if (DeepSeekDsmlFrame.isMarker(prefix.toString())) {
                        collectingDsml = true
                        if (completedFrame != null || prefix.length > maxFrameLength) invalidFrame = true
                        if (!invalidFrame) frame.append(prefix)
                        prefix.clear()
                    } else if (!opening.startsWith(prefix.toString()) &&
                        !DeepSeekDsmlFrame.couldStart(prefix.toString())
                    ) {
                        if (prefix.startsWith("<fcc-")) {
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
            if (!invalidFrame && completedFrame == null) completedFrame = frame.toString().trimEnd()
            else invalidFrame = true
            collectingDsml = false
        }
        if (collecting || discarding || prefix.startsWith("<fcc") ||
            DeepSeekDsmlFrame.isPartialMarker(prefix.toString())
        ) invalidFrame = true
        val visibleTail = if (invalidFrame) "" else prefix.toString()
        frame.clear()
        prefix.clear()
        return visibleTail
    }
}
