package io.github.eslamasabry.oc.engine.analytics.health

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Shared test vectors mirroring /fcc-releases/worker/report-vectors.json and log copy boundary rules.
 */
class ReportValidationTest {
    @Test
    fun `grapheme cluster counts match shared vectors`() {
        val vectors = listOf(
            "" to 0,
            "abc" to 3,
            "café" to 4,
            "cafe\u0301" to 4,
            "e\u0301\u0327" to 1,
            "Ti\u1ebfng Vi\u1ec7t" to 10,
            "\ud55c\uad6d\uc5b4" to 3,
            "\u1100\u1161\u11a8" to 1,
            "\u0928\u092e\u0938\u094d\u0924\u0947" to 3,
            "\u0645\u0631\u062d\u0628\u0627" to 5,
            "\u65e5\u672c\u8a9e" to 3,
            "line1\r\nline2" to 11,
            "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67\u200d\ud83d\udc66" to 1,
            "\ud83d\udc4b\ud83c\udffd" to 1,
            "\ud83c\udde7\ud83c\uddf7" to 1,
            "\ud83c\udde7\ud83c\uddf7\ud83c\uddfa\ud83c\uddf8" to 2,
            "1\ufe0f\u20e3" to 1,
            "#\ufe0f\u20e3" to 1,
            "\ud83c\udff4\udb40\udc67\udb40\udc62\udb40\udc65\udb40\udc6e\udb40\udc67\udb40\udc7f" to 1,
        )
        for ((text, expected) in vectors) {
            assertEquals(expected, ReportTextRules.countGraphemes(text), "Mismatch for: $text")
        }
    }

    @Test
    fun `emoji checks allow accented multilingual symbols and block emoji sequences`() {
        val allowed = listOf(
            "",
            "Falha ao abrir sessão (código 500) em São Paulo.",
            "Números 0123456789 # * e símbolos © ® ™ • → ✓ — ℹ ↩",
            "Tiếng Việt 日本語 한국어 العربية Кириллица Ελληνικά",
            "a\u0301e\u0302o\u0303c\u0327",
            "Erro na linha 42: NullPointerException",
        )
        for (text in allowed) {
            assertFalse(ReportTextRules.containsEmoji(text), "Unexpectedly blocked: $text")
        }

        val blocked = listOf(
            "App fechou \ud83d\ude00",
            "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67\u200d\ud83d\udc66",
            "\ud83d\udc4b\ud83c\udffd",
            "Brasil \ud83c\udde7\ud83c\uddf7",
            "Op\u00e7\u00e3o 1\ufe0f\u20e3",
            "Tag #\ufe0f\u20e3",
            "Keycap *\ufe0f\u20e3",
            "Cora\u00e7\u00e3o \u2764\ufe0f",
            "Cora\u00e7\u00e3o \u2764",
            "Marca \u00a9\ufe0f",
            "Sorriso \u263a\ufe0f",
            "Monitor \ud83d\udda5",
            "\ud83c\udff4\udb40\udc67\udb40\udc62\udb40\udc65\udb40\udc6e\udb40\udc67\udb40\udc7f",
            "Meio \ud83c\udde7",
            "Tom \ud83c\udffd",
        )
        for (text in blocked) {
            assertTrue(ReportTextRules.containsEmoji(text), "Expected emoji block for: $text")
        }
    }

    @Test
    fun `sanitize strips emojis and enforces 1000 grapheme cluster cap without splitting combining chars`() {
        val combining = "e\u0301".repeat(1005)
        val sanitized = ReportTextRules.sanitizeMessageInput(combining)
        assertEquals(1000, ReportTextRules.countGraphemes(sanitized.text))
        assertEquals(2000, sanitized.text.length)
        assertTrue(sanitized.truncatedLength)
        assertFalse(sanitized.rejectedEmoji)

        val pasted = ReportTextRules.sanitizeMessageInput("Erro\ud83d\ude00 no login\ud83c\udde7\ud83c\uddf7 hoje")
        assertEquals("Erro no login hoje", pasted.text)
        assertTrue(pasted.rejectedEmoji)
    }

    @Test
    fun `error log preparer caps above 10000 chars to 9999 preserving newest entries chronologically and valid json`() {
        val entries = (1..250).joinToString(",") { i ->
            """{"time":"2026-12-16T00:00:0${i % 10}Z","source":"Test","message":"Falha #$i detalhada com texto adicional suficiente para exceder o limite"}"""
        }
        val rawJson = """{"app":"opencode-mobile","privacy":"redacted-app-local","entryCount":250,"entries":[$entries]}"""
        assertTrue(rawJson.length > 10_000)

        val prepared = ErrorLogCopyPreparer.prepare(rawJson, listOf("[2026-12-16 01:00:00.000] ERROR App — Recentissima"))
        assertTrue(prepared.length <= 9_999)
        assertTrue(ErrorLogCopyPreparer.countLines(prepared) <= 2_000)

        val parsed = Json.parseToJsonElement(prepared) as JsonObject
        val kept = parsed["entries"]!!.jsonArray
        assertTrue(kept.isNotEmpty())
        assertTrue(kept.last().jsonObject["message"]!!.jsonPrimitive.content.contains("#250"))
        assertEquals("[2026-12-16 01:00:00.000] ERROR App — Recentissima", parsed["fccErrors"]!!.jsonArray.last().jsonPrimitive.content)
    }

    @Test
    fun `error log preparer keeps single oversized stack trace under 9999 preserving head and tail and valid json`() {
        val hugeStack = (1..400).joinToString("\n") { "at com.example.Class.frame$it(File.kt:$it)" }
        val rawJson = Json.encodeToString(
            JsonObject.serializer(),
            kotlinx.serialization.json.buildJsonObject {
                put("app", kotlinx.serialization.json.JsonPrimitive("opencode-mobile"))
                put("entryCount", kotlinx.serialization.json.JsonPrimitive(1))
                put(
                    "entries",
                    kotlinx.serialization.json.buildJsonArray {
                        add(
                            kotlinx.serialization.json.buildJsonObject {
                                put("source", kotlinx.serialization.json.JsonPrimitive("Crash"))
                                put("message", kotlinx.serialization.json.JsonPrimitive("IllegalStateException: falha crítica"))
                                put("stack", kotlinx.serialization.json.JsonPrimitive(hugeStack))
                            }
                        )
                    },
                )
            },
        )
        assertTrue(rawJson.length > 10_000)
        val prepared = ErrorLogCopyPreparer.prepare(rawJson, emptyList())
        assertTrue(prepared.length <= 9_999)
        assertTrue(ErrorLogCopyPreparer.countLines(prepared) <= 2_000)
        val parsed = Json.parseToJsonElement(prepared) as JsonObject
        val stack = parsed["entries"]!!.jsonArray.single().jsonObject["stack"]!!.jsonPrimitive.content
        assertTrue(stack.contains("frame1"))
        assertTrue(stack.contains("frame400"))
    }

    @Test
    fun `error log preparer limits plain text above 2000 lines under 10000 chars`() {
        val manyLines = (1..2500).map { "L$it" }
        val prepared = ErrorLogCopyPreparer.prepare("", manyLines)
        assertEquals(2000, ErrorLogCopyPreparer.countLines(prepared))
        assertTrue(prepared.length <= 10_000)
        val lines = prepared.split("\n")
        assertEquals("L501", lines.first())
        assertEquals("L2500", lines.last())
    }
}
