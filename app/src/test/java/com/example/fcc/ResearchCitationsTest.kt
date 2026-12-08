package com.example.fcc

import com.example.fcc.agent.ResearchCitation
import com.example.fcc.agent.ResearchSource
import com.example.fcc.agent.markdownWithResearchCitations
import com.example.fcc.agent.parseResearchCitations
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ResearchCitationsTest {
    private val first = "S012345abcdef"
    private val second = "Sfedcba543210"
    private val marker = "〔FCC:$first,$second〕"
    private val known = setOf(first, second)

    @Test fun neverDisplaysAnyPrefixWhileStreaming() {
        for (length in 1 until marker.length) {
            val split = parseResearchCitations("Primeira manchete." + marker.take(length), known)
            assertEquals("Primeira manchete.", split.text)
            assertTrue(split.citations.isEmpty())
        }
        val result = parseResearchCitations("Primeira manchete.$marker Segunda.", known)
        assertEquals("Primeira manchete. Segunda.", result.text)
        assertEquals(listOf(ResearchCitation(18, listOf(first, second))), result.citations)
    }

    @Test fun unknownMalformedAndInterruptedMarkersStayHiddenWithoutRemovingOrdinaryBrackets() {
        val raw = "A.〔FCC:S000000000000〕 B.〔outro〕 〔FCC:invalid\nC."
        assertEquals("A. B.〔outro〕 \nC.", parseResearchCitations(raw, known).text)
        assertTrue(parseResearchCitations(raw, known).citations.isEmpty())
    }

    @Test fun marksStayWithTheirClaimAcrossToolOffsetsAndHistoryRoundTrip() {
        val firstText = "Uma."
        val secondText = "\n\nDuas."
        val raw = "$firstText$marker$secondText〔FCC:$second〕"
        val result = parseResearchCitations(raw, known)
        val offset = result.cleanOffset(firstText.length + marker.length)
        assertEquals(firstText.length, offset)
        val original = Saved(
            result.text, result.citations, listOf(
                ResearchSource(first, "https://example.com/a", "A", "Exemplo"),
                ResearchSource(second, "https://example.org/b", "B", "Outro"),
            ),
        )
        val loaded = Json.decodeFromString(Saved.serializer(), Json.encodeToString(Saved.serializer(), original))
        assertEquals(original, loaded)
        assertFalse(loaded.text.contains(first))
        assertEquals(firstText + marker, markdownWithResearchCitations(loaded.text, loaded.citations, 0, offset))
        assertEquals("$secondText〔FCC:$second〕", markdownWithResearchCitations(loaded.text, loaded.citations, offset))
        assertEquals(emptyList<ResearchCitation>(), parseResearchCitations(raw, emptySet()).citations)
    }

    @Serializable
    private data class Saved(val text: String, val citations: List<ResearchCitation>, val sources: List<ResearchSource>)
}
