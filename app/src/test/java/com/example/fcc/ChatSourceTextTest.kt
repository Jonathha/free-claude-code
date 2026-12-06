package com.example.fcc

import com.example.fcc.ui.components.extractChatSourceLinks
import com.example.fcc.ui.components.removeSourceMarkdownLinks
import com.example.fcc.ui.components.streamingSourceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSourceTextTest {
    private val ge = "[Fonte: ge](https://ge.globo.com/materia)"
    private val uol = "[Fonte: UOL](https://www.uol.com.br/materia)"

    @Test fun parenthesizedCitationLeavesNoEmptyParenthesesOrSpaceBeforePeriod() {
        val raw = "A lista foi divulgada ($ge)."
        assertEquals("A lista foi divulgada.", removeSourceMarkdownLinks(raw))
        val sources = extractChatSourceLinks(raw)
        assertEquals("ge.globo.com", sources.single().host)
        assertEquals("https://ge.globo.com/materia", sources.single().url)
    }

    @Test fun groupedAdjacentAndNestedCitationsAreRemovedWithoutLosingTheirSources() {
        for (raw in listOf(
            "A lista ($ge, $uol) saiu.",
            "A lista ($ge e $uol) saiu.",
            "A lista (($ge); ($uol)) saiu.",
            "A lista ($ge) ($uol) saiu.",
            "A lista (\n$ge,\n$uol\n) saiu.",
        )) {
            assertEquals(raw, "A lista saiu.", removeSourceMarkdownLinks(raw))
            assertEquals(listOf("ge.globo.com", "uol.com.br"), extractChatSourceLinks(raw).map { it.host })
        }
    }

    @Test fun meaningfulParenthesesAndLiteralEmptyParenthesesStay() {
        val raw = "A lista (ainda provisória ($ge)) saiu ()."
        assertEquals("A lista (ainda provisória) saiu ().", removeSourceMarkdownLinks(raw))
        assertEquals("Versão (2027).", removeSourceMarkdownLinks("Versão (2027)."))
        assertEquals("Use \\(x\\).", removeSourceMarkdownLinks("Use \\(x\\) ($ge)."))
    }

    @Test fun ordinaryLinksRemainAsLabelsEvenInsideParentheses() {
        val raw = "Leia (o [guia](https://example.org/guia) $ge)."
        assertEquals("Leia (o guia).", removeSourceMarkdownLinks(raw))
        assertEquals(listOf("guia", "ge"), extractChatSourceLinks(raw).map { it.title })
    }

    @Test fun codeAndInvalidLinksAreNotInterpretedAsCitations() {
        val code = "`fun() ($ge)`"
        assertEquals("Use $code.", removeSourceMarkdownLinks("Use $code ($uol)."))
        assertEquals(listOf("UOL"), extractChatSourceLinks("Use $code ($uol).").map { it.title })
        val invalid = "Saiu ([Fonte: teste](https://bad_host.com/artigo))."
        assertEquals(invalid, removeSourceMarkdownLinks(invalid))
        assertTrue(extractChatSourceLinks(invalid).isEmpty())
    }

    @Test fun streamingKeepsAnIncompleteLabelButNotAnOrphanedParenthesis() {
        val incomplete = streamingSourceText("Saiu ([Fonte: ge](https://ge.globo.com/mat")
        assertEquals("Saiu (Fonte: ge", removeSourceMarkdownLinks(incomplete))
        assertEquals("Saiu", removeSourceMarkdownLinks(streamingSourceText("Saiu ($ge")))
        assertEquals("Saiu?", removeSourceMarkdownLinks(streamingSourceText("Saiu ($ge)?")))
        assertEquals("Saiu (com confirmação).",
            removeSourceMarkdownLinks("Saiu (com confirmação $ge)."))
    }

    @Test fun unwrappedCitationsRespectPunctuationAndLineBreaks() {
        assertEquals("Saiu!\nPróxima linha.", removeSourceMarkdownLinks("Saiu $ge !\nPróxima linha."))
        assertEquals("Saiu agora.", removeSourceMarkdownLinks("Saiu $ge agora."))
        assertEquals("", removeSourceMarkdownLinks("($ge)"))
    }
}
