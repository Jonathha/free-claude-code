package com.example.fcc

import com.example.fcc.agent.AgentStepIconKind
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.ui.components.activityTitle
import com.example.fcc.ui.components.hasActivityDetails
import com.example.fcc.ui.screens.summaryProgressSteps
import org.junit.Assert.*
import org.junit.Test

class SummaryProgressStepsTest {
    private fun tool(id: String, offset: Int) = AgentStepRecord(
        id = id, title = "Ler arquivo", textOffset = offset,
        iconKind = AgentStepIconKind.FILE, detail = "arquivo",
    )

    @Test fun publicUpdatesArePlainNonExpandableRows() {
        val first = "Verificando o arquivo."
        val second = "Conferindo o resultado."
        val text = first + "\n\n" + second + "\n\nResposta final."
        val a = tool("a", first.length)
        val b = tool("b", first.length + 2 + second.length)
        val rows = summaryProgressSteps(text, listOf(a, b))
        assertEquals(listOf(first, a.title, second, b.title), rows.map { activityTitle(it) })
        assertFalse(hasActivityDetails(rows[0]))
        assertTrue(hasActivityDetails(rows[1]))
        assertFalse(hasActivityDetails(rows[2]))
        assertEquals(a, rows[1])
        assertEquals(b, rows[3])
    }

    @Test fun rawThinkingIsNotShownOrExpandable() {
        val raw = AgentStepRecord(title = "raw private text", resultDetail = "raw private text",
            status = AgentStepStatus.DONE)
        assertEquals("Análise concluída", activityTitle(raw))
        assertFalse(hasActivityDetails(raw))
    }

    @Test fun internalThinkingDoesNotAddNoiseOrHideUnknownTools() {
        val raw = AgentStepRecord(title = "private", resultDetail = "private")
        val unknown = AgentStepRecord(id = "unknown", title = "Outra ferramenta",
            toolName = "custom_tool", detail = "resultado")
        assertEquals(listOf(raw, unknown), summaryProgressSteps("", listOf(raw, unknown)))
        assertTrue(hasActivityDetails(unknown))
        assertEquals(unknown.title, activityTitle(unknown))
        assertEquals(listOf(raw), summaryProgressSteps("", listOf(raw)))
    }

    @Test fun explicitProgressKeepsRealStagesAndDoesNotReclassifyAnswer() {
        val first = AgentStepRecord(id = "a", title = "Conferindo informações",
            toolName = "progress_note", status = AgentStepStatus.DONE)
        val second = tool("b", 9)
        val rows = summaryProgressSteps("Resposta.", listOf(first, second))
        assertEquals(listOf(first, second), rows)
        assertEquals(first.title, activityTitle(first))
        assertFalse(hasActivityDetails(first))
    }

    @Test fun repeatedAndInvalidOffsetsDoNotDuplicateNotes() {
        val text = "Conferindo."
        val a = tool("a", 999)
        val b = tool("b", 0)
        val rows = summaryProgressSteps(text, listOf(a, b))
        assertEquals(3, rows.size)
        assertEquals(text, rows.first().title)
        assertEquals(listOf(a, b), rows.drop(1))
    }

    @Test fun finalTextAndLongOrCodeTextAreNotProgressNotes() {
        assertTrue(summaryProgressSteps("Resposta final.", emptyList()).isEmpty())
        for (text in listOf("x".repeat(241), "```kotlin", "linha 1\nlinha 2", " ")) {
            val a = tool("a", text.length)
            assertEquals(listOf(a), summaryProgressSteps(text, listOf(a)))
        }
    }
}
