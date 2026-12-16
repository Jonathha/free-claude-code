package com.example.fcc

import com.example.fcc.ui.components.ComposerDraftSync
import org.junit.Assert.*
import org.junit.Test

class ComposerDraftSyncTest {
    @Test fun ordinaryEditsAndEchoesDoNotResetSelection() {
        val sync = ComposerDraftSync("")
        val changes = mutableListOf<String>()
        sync.publish("Olá", changes::add)
        assertFalse(sync.acceptExternal("Olá"))
        repeat(10) { sync.publish("Olá", changes::add) }
        assertEquals(listOf("Olá"), changes)
    }

    @Test fun resetAfterSendWorksEvenBeforeIntermediateRecomposition() {
        val sync = ComposerDraftSync("")
        val changes = mutableListOf<String>()
        sync.publish("texto final", changes::add)
        assertTrue(sync.acceptExternal(""))
        sync.publish("", changes::add)
        assertEquals(listOf("texto final"), changes)
    }

    @Test fun voiceReplacementAndCancelDoNotEchoExternalText() {
        val sync = ComposerDraftSync("rascunho")
        val changes = mutableListOf<String>()
        assertTrue(sync.acceptExternal("texto ditado"))
        sync.publish("texto ditado", changes::add)
        assertTrue(sync.acceptExternal("rascunho"))
        sync.publish("rascunho", changes::add)
        assertTrue(changes.isEmpty())
    }

    @Test fun rapidEditsAndMultilinePasteKeepTheLatestDraft() {
        val sync = ComposerDraftSync("")
        val changes = mutableListOf<String>()
        val text = (1..100).joinToString("\n") { "Linha $it 😀" }
        sync.publish("a", changes::add)
        sync.publish(text, changes::add)
        assertFalse(sync.acceptExternal(text))
        sync.publish(text, changes::add)
        assertEquals(listOf("a", text), changes)
        assertTrue(sync.acceptExternal("outro texto"))
    }
}
