package com.example.fcc

import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.ui.screens.AssistantTimelineItem
import com.example.fcc.ui.screens.buildAssistantTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTimelineTest {
    private fun step(offset: Int, title: String = "passo") =
        AgentStepRecord(title = title, textOffset = offset)

    @Test
    fun interleavesTextAndActivityInRealOrder() {
        val pre = "Vou verificar o arquivo."
        val post = "Pronto, está correto."
        val text = pre + "\n\n" + post
        val items = buildAssistantTimeline(text, listOf(step(pre.length)))
        assertEquals(3, items.size)
        assertEquals(AssistantTimelineItem.Text(pre), items[0])
        assertTrue(items[1] is AssistantTimelineItem.Activity)
        assertEquals(AssistantTimelineItem.Text(post), items[2])
    }

    @Test
    fun groupsConsecutiveStepsWithoutTextBetween() {
        val items = buildAssistantTimeline("Resultado final.", listOf(step(0, "a"), step(0, "b")))
        assertEquals(2, items.size)
        assertEquals(2, (items[0] as AssistantTimelineItem.Activity).steps.size)
        assertEquals(AssistantTimelineItem.Text("Resultado final."), items[1])
    }

    @Test
    fun blankGapDoesNotSplitActivityGroup() {
        val text = "Oi\n\n"
        val items = buildAssistantTimeline(text, listOf(step(2, "a"), step(text.length, "b")))
        assertEquals(2, items.size)
        assertEquals(AssistantTimelineItem.Text("Oi"), items[0])
        assertEquals(2, (items[1] as AssistantTimelineItem.Activity).steps.size)
    }

    @Test
    fun offsetBeyondTextIsClampedAndNoStepsKeepsPlainText() {
        val clamped = buildAssistantTimeline("abc", listOf(step(999)))
        assertEquals(AssistantTimelineItem.Text("abc"), clamped[0])
        assertTrue(clamped[1] is AssistantTimelineItem.Activity)

        val plain = buildAssistantTimeline("só resposta", emptyList())
        assertEquals(listOf<AssistantTimelineItem>(AssistantTimelineItem.Text("só resposta")), plain)
    }
}
