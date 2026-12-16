package com.example.fcc.auth

import kotlinx.serialization.json.*

/** Decodes the alternate textual format without changing the FCC request-bound protocol. */
internal object DeepSeekDsmlFrame {
    private const val MARKER = "<｜｜DSML｜｜"
    private const val CLOSE_MARKER = "</｜｜DSML｜｜"
    private val calls = Regex("""<｜｜DSML｜｜[ \t]*calls[ \t]*>""")
    private val invoke = Regex("""<｜｜DSML｜｜[ \t]*invoke[ \t]+name="([A-Za-z_][A-Za-z0-9_]*)"[ \t]*>""")
    private val parameter = Regex("""<｜｜DSML｜｜[ \t]*parameter[ \t]+name="([A-Za-z_][A-Za-z0-9_]*)"[ \t]+string="(true|false)"[ \t]*>""")
    private val parameterEnd = Regex("""</｜｜DSML｜｜[ \t]*parameter[ \t]*>""")
    private val invokeEnd = Regex("""</｜｜DSML｜｜[ \t]*invoke[ \t]*>""")
    private val callsEnd = Regex("""</｜｜DSML｜｜[ \t]*calls[ \t]*>""")

    // ASCII variants are reserved for filtering only. decode() still requires the exact
    // supported Unicode protocol, so a variant cannot acquire execution permission.
    private val reservedMarkers = listOf(MARKER, CLOSE_MARKER, "<|DSML|", "</|DSML|", "<||DSML||", "</||DSML||")
    fun isMarker(text: String): Boolean = text in reservedMarkers
    fun couldStart(text: String): Boolean = reservedMarkers.any { it.startsWith(text) }
    fun isPartialMarker(text: String): Boolean =
        (text.startsWith("<｜") || text.startsWith("</｜") || text.startsWith("<|") || text.startsWith("</|")) && couldStart(text)

    fun decode(text: String, maxLength: Int): JsonObject? {
        if (text.length > maxLength) return null
        var cursor = 0
        fun consume(pattern: Regex): MatchResult? {
            val match = pattern.matchAt(text, cursor) ?: return null
            cursor = match.range.last + 1
            return match
        }
        fun whitespace() {
            while (cursor < text.length && text[cursor] in " \t\r\n") cursor++
        }

        val wrapped = consume(calls) != null
        whitespace()
        val name = consume(invoke)?.groupValues?.get(1) ?: return null
        val arguments = linkedMapOf<String, JsonElement>()
        while (true) {
            whitespace()
            if (consume(invokeEnd) != null) break
            val tag = consume(parameter) ?: return null
            val key = tag.groupValues[1]
            if (key in arguments) return null
            val end = parameterEnd.find(text, cursor) ?: return null
            val raw = text.substring(cursor, end.range.first)
            if (MARKER in raw || CLOSE_MARKER in raw || "<fcc-terminal:" in raw) return null
            val value = if (tag.groupValues[2] == "true") JsonPrimitive(raw)
                else runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: return null
            if (tag.groupValues[2] == "false" && value is JsonPrimitive && value.isString) return null
            arguments[key] = value
            cursor = end.range.last + 1
        }
        whitespace()
        val hasClosing = consume(callsEnd) != null
        // A read-only single invoke can omit the opening calls tag while still
        // closing the calls block (as emitted by some Web models).
        if (wrapped && !hasClosing) return null
        whitespace()
        if (cursor != text.length) return null
        return buildJsonObject {
            put("tool", name)
            put("arguments", JsonObject(arguments))
        }
    }

    // The alternate format has no FCC request ID. Do not use it for commands,
    // mutations or credential-bearing requests; these retain the existing protocol.
    fun isReadOnlyRecovery(call: DeepSeekLocalToolCall): Boolean = when (call.name) {
        "web_search" -> true
        "fetch_url" -> {
            val args = call.arguments
            val method = (args["method"] as? JsonPrimitive)?.content?.trim()?.uppercase() ?: "GET"
            val headers = args["headers"] as? JsonObject
            method in setOf("GET", "HEAD") && "body" !in args &&
                (headers == null || headers.all { (key, value) ->
                    key.lowercase() in setOf("accept", "accept-language", "user-agent") &&
                        value is JsonPrimitive && value.isString && "{{secret:" !in value.content
                }) &&
                "{{secret:" !in args.toString()
        }
        else -> false
    }
}
