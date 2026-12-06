package com.example

import com.example.fcc.memory.MemoryEntry
import com.example.fcc.memory.MemorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsMemoryHtmlTest {
    private val id = "12345678-9abc-4def-8a01-23456789abcd"
    private val prefix = "fcc-memory://action/"
    private val template = "__THEME_CLASS__|__MEMORY_USAGE__|__MEMORY_USED__|__MEMORY_LIMIT__|__MEMORY_LIST__"

    @Test
    fun onlyExactLocalRoutesAndVersionedIdsAreAccepted() {
        assertEquals(MemorySettingsAction.Back, MemorySettingsAction.fromUrl(prefix + "back"))
        assertEquals(MemorySettingsAction.Info, MemorySettingsAction.fromUrl(prefix + "info"))
        assertEquals(MemorySettingsAction.Clear, MemorySettingsAction.fromUrl(prefix + "clear"))
        assertEquals(MemorySettingsAction.Delete(id, 7), MemorySettingsAction.fromUrl(prefix + "delete/$id/7"))
        listOf(
            "https://action/delete/$id/7",
            "$prefix%63lear",
            "${prefix}clear?yes=1",
            "${prefix}delete/$id/7#again",
            "${prefix}delete/$id/9223372036854775808",
            "${prefix}delete/../7",
            "fcc-memory://action@elsewhere/delete/$id/7",
        ).forEach { assertNull(MemorySettingsAction.fromUrl(it)) }
    }

    @Test
    fun noteAndProjectNameRenderAsTextAndCannotCreateActions() {
        val scope = "scope"
        val note = "<a href=\"fcc-memory://action/clear\">x</a>\n& __MEMORY_USED__"
        val snapshot = MemorySnapshot(1, listOf(MemoryEntry(id, scope, note, 7)), 81)
        val html = settingsMemoryHtml(template, true, snapshot, mapOf(scope to "<script>bad()</script>"))
        assertTrue(html.startsWith("dark|81 / 50.000|81|50000|"))
        assertTrue(html.contains("&lt;script&gt;bad()&lt;/script&gt;"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;a href=&quot;fcc-memory://action/clear&quot;&gt;x&lt;/a&gt;\n&amp; __MEMORY_USED__"))
        assertTrue(html.contains("href=\"fcc-memory://action/delete/$id/7\""))
        assertFalse(html.contains("<a href=\"fcc-memory://action/clear\""))
        assertTrue(html.contains("Apagar toda a memória"))
    }

    @Test
    fun emptyMemoryDoesNotOfferDeleteOrClear() {
        val html = settingsMemoryHtml(template, false, MemorySnapshot(1, emptyList(), 0), emptyMap())
        assertTrue(html.startsWith("light|0 / 50.000|0|50000|"))
        assertTrue(html.contains("Nenhuma anotação salva ainda."))
        assertFalse(html.contains("fcc-memory://action/clear"))
    }

    @Test
    fun unreadableMemoryDoesNotPretendItIsEmptyAndAllowsExplicitReset() {
        val html = settingsMemoryHtml(template, false, MemorySnapshot(0, emptyList(), 0), emptyMap(), unavailable = true)
        assertTrue(html.contains("— / 50.000"))
        assertTrue(html.contains("fcc-memory://action/clear"))
        assertFalse(html.contains("Nenhuma anotação salva ainda."))
    }
}
