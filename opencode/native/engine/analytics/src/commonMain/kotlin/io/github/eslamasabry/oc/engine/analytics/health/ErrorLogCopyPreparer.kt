package io.github.eslamasabry.oc.engine.analytics.health

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Prepares an immutable, redacted copy of error logs for problem report submission without
 * altering, truncating or deleting the original logs stored on the device.
 */
public object ErrorLogCopyPreparer {
    public const val MAX_LINES: Int = 2000
    public const val MAX_CHARS_WITHIN_LIMIT: Int = 10_000
    public const val MAX_CHARS_WHEN_REDUCED: Int = 9_999

    private const val OMITTED_BLOCK_MARKER = "\n... [trecho intermediário omitido] ...\n"
    private const val OMITTED_INLINE_MARKER = " ... [trecho intermediário omitido] ... "

    private val PRETTY_JSON = Json { prettyPrint = true }
    private val COMPACT_JSON = Json { prettyPrint = false }

    public fun countLines(text: String): Int =
        if (text.isEmpty()) 0 else text.split("\r\n", "\r", "\n").size

    public fun prepare(openCodeErrorLog: String, fccErrorLines: List<String>): String {
        val cleanFcc = fccErrorLines.map { it.trimEnd('\r', '\n') }.filter { it.isNotBlank() }
        val trimmedOpenCode = openCodeErrorLog.trim()
        if (trimmedOpenCode.isEmpty() && cleanFcc.isEmpty()) return ""

        val parsedJson =
            if (trimmedOpenCode.startsWith("{")) {
                runCatching { Json.parseToJsonElement(trimmedOpenCode) as? JsonObject }.getOrNull()
            } else {
                null
            }

        if (parsedJson != null) {
            val combinedObj = mergeFccErrors(parsedJson, cleanFcc)
            val rawPretty = encode(combinedObj, pretty = true)
            if (rawPretty.length <= MAX_CHARS_WITHIN_LIMIT && countLines(rawPretty) <= MAX_LINES) {
                return rawPretty
            }
            val targetMaxChars =
                if (rawPretty.length > MAX_CHARS_WITHIN_LIMIT) MAX_CHARS_WHEN_REDUCED else MAX_CHARS_WITHIN_LIMIT
            return reduceJson(combinedObj, targetMaxChars, MAX_LINES)
        }

        val combinedLines = buildList {
            if (openCodeErrorLog.isNotEmpty()) {
                addAll(openCodeErrorLog.split("\r\n", "\r", "\n").dropLastWhile { it.isEmpty() })
            }
            addAll(cleanFcc)
        }
        val rawPlain = combinedLines.joinToString("\n")
        if (rawPlain.isEmpty()) return ""
        if (rawPlain.length <= MAX_CHARS_WITHIN_LIMIT && countLines(rawPlain) <= MAX_LINES) {
            return rawPlain
        }
        val targetMaxChars =
            if (rawPlain.length > MAX_CHARS_WITHIN_LIMIT) MAX_CHARS_WHEN_REDUCED else MAX_CHARS_WITHIN_LIMIT
        return reducePlainLines(combinedLines, targetMaxChars, MAX_LINES)
    }

    private fun mergeFccErrors(base: JsonObject, fccLines: List<String>): JsonObject {
        if (fccLines.isEmpty()) return base
        return buildJsonObject {
            for ((k, v) in base) {
                if (k != "fccErrors") put(k, v)
            }
            put("fccErrors", JsonArray(fccLines.map(::JsonPrimitive)))
        }
    }

    private fun encode(obj: JsonObject, pretty: Boolean): String =
        (if (pretty) PRETTY_JSON else COMPACT_JSON).encodeToString(JsonObject.serializer(), obj)

    private fun reduceJson(base: JsonObject, targetMaxChars: Int, targetMaxLines: Int): String {
        val entries = base["entries"]?.let { runCatching { it.jsonArray.toMutableList() }.getOrNull() } ?: mutableListOf()
        val pmObj = base["processMemory"]?.let { runCatching { it.jsonObject }.getOrNull() }
        val pmEntries = pmObj?.get("entries")?.let { runCatching { it.jsonArray.toMutableList() }.getOrNull() } ?: mutableListOf()
        val fccErrors = base["fccErrors"]?.let { runCatching { it.jsonArray.toMutableList() }.getOrNull() } ?: mutableListOf()
        var includePerfDebug = "perfDebug" in base

        fun currentObj(): JsonObject = buildJsonObject {
            for ((k, v) in base) {
                when (k) {
                    "entryCount" -> put("entryCount", JsonPrimitive(entries.size))
                    "entries" -> put("entries", JsonArray(entries))
                    "processMemory" -> {
                        if (pmEntries.isNotEmpty()) {
                            put("processMemory", buildJsonObject {
                                for ((pk, pv) in pmObj.orEmpty()) {
                                    when (pk) {
                                        "entryCount" -> put("entryCount", JsonPrimitive(pmEntries.size))
                                        "entries" -> put("entries", JsonArray(pmEntries))
                                        else -> put(pk, pv)
                                    }
                                }
                            })
                        }
                    }
                    "fccErrors" -> {
                        if (fccErrors.isNotEmpty()) {
                            put("fccErrors", JsonArray(fccErrors))
                        }
                    }
                    "perfDebug" -> {
                        if (includePerfDebug) put("perfDebug", v)
                    }
                    else -> put(k, v)
                }
            }
        }

        fun tryFit(obj: JsonObject): String? {
            val pretty = encode(obj, pretty = true)
            if (pretty.length <= targetMaxChars && countLines(pretty) <= targetMaxLines) return pretty
            val compact = encode(obj, pretty = false)
            if (compact.length <= targetMaxChars && countLines(compact) <= targetMaxLines) return compact
            return null
        }

        // Phase 1: drop secondary processMemory/perfDebug oldest items first.
        while (pmEntries.isNotEmpty()) {
            tryFit(currentObj())?.let { return it }
            pmEntries.removeAt(0)
        }
        if (includePerfDebug) {
            tryFit(currentObj())?.let { return it }
            includePerfDebug = false
        }

        // Phase 2: drop oldest items from fccErrors and entries while keeping newest entries in chronological order.
        while (entries.size + fccErrors.size > 1) {
            tryFit(currentObj())?.let { return it }
            if (entries.size > 1 && (fccErrors.isEmpty() || entries.size >= fccErrors.size)) {
                entries.removeAt(0)
            } else if (fccErrors.size > 1) {
                fccErrors.removeAt(0)
            } else if (fccErrors.isNotEmpty()) {
                fccErrors.removeAt(0)
            } else {
                entries.removeAt(0)
            }
        }

        tryFit(currentObj())?.let { return it }

        // Phase 3: single newest entry (or metadata) still exceeds budget; shrink longest string fields preserving head+tail.
        var candidate = currentObj()
        val steps = listOf(4096, 2048, 1024, 512, 256, 128, 64)
        for (limit in steps) {
            candidate = shrinkSingleRecordJson(candidate, limit)
            tryFit(candidate)?.let { return it }
        }

        // Phase 4: enforce hard cap if top-level metadata itself is oversized.
        var finalBudget = 32
        while (finalBudget >= 0) {
            candidate = shrinkAllStrings(candidate, finalBudget)
            val compact = encode(candidate, pretty = false)
            if (compact.length <= targetMaxChars && countLines(compact) <= targetMaxLines) return compact
            finalBudget = if (finalBudget == 0) -1 else finalBudget / 2
        }

        // Fallback minimal valid JSON object guaranteed under limit.
        val minimal = buildJsonObject {
            put("privacy", JsonPrimitive("redacted-app-local"))
            put("truncated", JsonPrimitive(true))
        }
        return encode(minimal, pretty = false)
    }

    private fun shrinkSingleRecordJson(obj: JsonObject, maxFieldChars: Int): JsonObject =
        buildJsonObject {
            for ((k, v) in obj) {
                when (k) {
                    "entries" -> put(k, JsonArray(v.jsonArray.map { shrinkElementFields(it, maxFieldChars) }))
                    "fccErrors" -> put(k, JsonArray(v.jsonArray.map { shrinkElementFields(it, maxFieldChars) }))
                    else -> put(k, v)
                }
            }
        }

    private fun shrinkElementFields(el: JsonElement, maxFieldChars: Int): JsonElement = when (el) {
        is JsonPrimitive ->
            if (el.isString && el.content.length > maxFieldChars) {
                JsonPrimitive(keepHeadAndTail(el.content, maxFieldChars, OMITTED_INLINE_MARKER))
            } else el
        is JsonObject -> buildJsonObject {
            for ((k, v) in el) {
                if (v is JsonPrimitive && v.isString && v.content.length > maxFieldChars && (k == "stack" || k == "message" || k == "detail")) {
                    put(k, JsonPrimitive(keepHeadAndTail(v.content, maxFieldChars, OMITTED_BLOCK_MARKER)))
                } else {
                    put(k, shrinkElementFields(v, maxFieldChars))
                }
            }
        }
        is JsonArray -> JsonArray(el.map { shrinkElementFields(it, maxFieldChars) })
    }

    private fun shrinkAllStrings(el: JsonElement, maxFieldChars: Int): JsonObject =
        (shrinkElementFields(el, maxFieldChars) as? JsonObject) ?: JsonObject(emptyMap())

    private fun reducePlainLines(lines: List<String>, targetMaxChars: Int, targetMaxLines: Int): String {
        val nonEmpty = lines.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return ""
        val selectedReversed = mutableListOf<String>()
        var currentChars = 0
        for (i in nonEmpty.indices.reversed()) {
            val line = nonEmpty[i]
            val addedChars = if (selectedReversed.isEmpty()) line.length else line.length + 1
            if (selectedReversed.size + 1 <= targetMaxLines && currentChars + addedChars <= targetMaxChars) {
                selectedReversed.add(line)
                currentChars += addedChars
            } else {
                break
            }
        }
        if (selectedReversed.isNotEmpty()) {
            return selectedReversed.asReversed().joinToString("\n")
        }
        // Single newest line itself exceeds targetMaxChars -> preserve head & tail safely across grapheme clusters.
        val single = keepHeadAndTail(nonEmpty.last(), targetMaxChars, OMITTED_INLINE_MARKER)
        return ReportTextRules.truncatePrefixUtf16(single, targetMaxChars)
    }

    internal fun keepHeadAndTail(text: String, maxChars: Int, marker: String): String {
        if (maxChars <= 0) return ""
        if (text.length <= maxChars) return text
        if (maxChars <= marker.length + 16) {
            return ReportTextRules.truncatePrefixUtf16(text, maxChars)
        }
        val available = maxChars - marker.length
        val headBudget = (available * 55) / 100
        val tailBudget = available - headBudget
        val head = ReportTextRules.truncatePrefixUtf16(text, headBudget)
        val tail = ReportTextRules.truncateSuffixUtf16(text, tailBudget)
        val joined = head + marker + tail
        return if (joined.length <= maxChars) joined else ReportTextRules.truncatePrefixUtf16(joined, maxChars)
    }
}
