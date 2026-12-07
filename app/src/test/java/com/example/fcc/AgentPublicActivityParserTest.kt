package com.example.fcc

import com.example.fcc.agent.AgentPublicActivityParser
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentPublicActivityParserTest {
    private fun check(input: String, expected: String, titles: List<String>) {
        for (size in 1..input.length) {
            val parser = AgentPublicActivityParser()
            val text = StringBuilder()
            val notes = mutableListOf<String>()
            input.chunked(size).forEach { parser.accept(it, { t -> text.append(t) }, { n -> notes.add(n) }) }
            parser.finish({ text.append(it) }, { notes.add(it) })
            assertEquals("chunk size $size", expected, text.toString())
            assertEquals("chunk size $size", titles, notes)
        }
    }

    @Test fun activityIsSeparateAndWorksAcrossTokenBoundaries() {
        check("[[FCC_ACTIVITY: Conferindo dados]]\r\n[[FCC_ACTIVITY: Comparando]]\n**Resultado**",
            "**Resultado**", listOf("Conferindo dados", "Comparando"))
        check("[[FCC_ACTIVITY: Analisando]]", "", listOf("Analisando"))
    }

    @Test fun ordinaryMarkdownIsPreservedAndMalformedActivityIsHidden() {
        val ordinary = "Texto [com colchetes]\n[link](https://x.com)\n[[FCC_ACTIVITY: inválido\nResposta"
        check(ordinary, "Texto [com colchetes]\n[link](https://x.com)\nResposta", emptyList())
        val oversized = "[[FCC_ACTIVITY: " + "x".repeat(300) + "]]\nfim"
        check(oversized, "fim", emptyList())
    }

    @Test fun workNotesAndUpdatesAreSeparatedAtEveryChunkSize() {
        val input = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Entendendo]]\nNota de trabalho\n" +
            "[[FCC_ACTIVITY_UPDATE: Revisando]]\nOutra nota\n[[FCC_WORK_END]]\nResposta"
        for (size in 1..input.length) {
            val parser = AgentPublicActivityParser()
            val visible = StringBuilder()
            val work = StringBuilder()
            val events = mutableListOf<String>()
            val text: (String) -> Unit = { visible.append(it) }
            val create: (String) -> Unit = { events.add("create:" + it) }
            val update: (String) -> Unit = { events.add("update:" + it) }
            val done: () -> Unit = { events.add("done") }
            val note: (String) -> Unit = { work.append(it) }
            input.chunked(size).forEach { parser.accept(it, text, create, update, done, note) }
            parser.finish(text, create, update, done, note)
            assertEquals("Resposta", visible.toString())
            assertEquals("Nota de trabalho\nOutra nota\n", work.toString())
            assertEquals(listOf("create:Entendendo", "update:Revisando", "done"), events)
        }
    }

    @Test fun titleUpdatesAreEmittedDuringTheOpenBlockBeforeTheNextStage() {
        val parser = AgentPublicActivityParser()
        val events = mutableListOf<String>()
        val visible = StringBuilder()
        val work = StringBuilder()
        fun stream(part: String) = part.chunked(3).forEach { chunk ->
            parser.accept(chunk, { visible.append(it) }, { events.add("open:$it") },
                { events.add("update:$it") }, { events.add("close") }, { work.append(it) })
        }

        stream("[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Conferindo a ordem das operações]]\n")
        assertEquals(listOf("open:Conferindo a ordem das operações"), events)
        stream("Nota interna\n[[FCC_ACTIVITY_UPDATE: A multiplicação não tinha prioridade]]\n")
        assertEquals(listOf("open:Conferindo a ordem das operações",
            "update:A multiplicação não tinha prioridade"), events)
        assertEquals("", visible.toString())

        stream("[[FCC_WORK_END]]\n[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Verificando a correção]]\n")
        assertEquals(listOf("open:Conferindo a ordem das operações",
            "update:A multiplicação não tinha prioridade", "close", "open:Verificando a correção"), events)
        stream("[[FCC_WORK_END]]\nResposta final")
        parser.finish({ visible.append(it) }, { events.add("open:$it") })
        assertEquals("close", events.last())
        assertEquals("Nota interna\n", work.toString())
        assertEquals("Resposta final", visible.toString())
    }

    @Test fun distinctActivitiesWithinOneObjectiveRemainSeparateAcrossEveryChunkSize() {
        val input = "[[FCC_ACTIVITY: Avaliando entradas]]\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_ACTIVITY: Conferindo precedência]]\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_ACTIVITY: Revisando erros]]\n[[FCC_ACTIVITY_DONE]]\nResultado"
        check(input, "Resultado", listOf("Avaliando entradas", "Conferindo precedência", "Revisando erros"))
        check("[[FCC_WORK_BEGIN]]\n" + input.substringBefore("Resultado") + "[[FCC_WORK_END]]\nResultado",
            "Resultado", listOf("Avaliando entradas", "Conferindo precedência", "Revisando erros"))
    }

    @Test fun incompleteWorkNeverLeaksIntoAnswer() {
        check("[[FCC_WORK_BEGIN]]\nNota incompleta\n[[FCC_ACTIVITY_UPDATE: parcial", "", emptyList())
    }

    @Test fun endMarkerAllowsWhitespaceCaseAndInlineAnswer() {
        check("  [[fcc_work_begin]]  \nnotas\n\t[[fcc_work_end]]   Resposta\nMais",
            "Resposta\nMais", emptyList())
        check("[[FCC_WORK_BEGIN]]\nnotas\n[[FCC_FINAL]]\nResposta", "Resposta", emptyList())
        check("  [[fcc_activity: Conferindo]]  \nResposta", "Resposta", listOf("Conferindo"))
        check("  texto comum\n\tindentado", "  texto comum\n\tindentado", emptyList())
        check("[[FCC_WORK_BEGIN]]\nnotas\n[[FCC_WORK_END]] " + "x".repeat(500),
            "x".repeat(500), emptyList())
    }

    @Test fun fencedMarkersInsideNotesCannotEndTheHiddenBlock() {
        val fence = "\u0060\u0060\u0060"
        check("[[FCC_WORK_BEGIN]]\n${fence}txt\n[[FCC_WORK_END]]\n$fence\nnota\n[[FCC_FINAL]]\nResposta",
            "Resposta", emptyList())
        check("[[FCC_WORK_BEG\nnota\n[[FCC_FINAL]]\nResposta", "Resposta", emptyList())
    }

    @Test fun fencedCodeIsNotAnActivity() {
        val fence = "```"
        val code = "${fence}txt\n[[FCC_ACTIVITY: literal]]\n$fence\n"
        check(code + "[[FCC_ACTIVITY: Validando]]\nfim", code + "fim", listOf("Validando"))
        val tilde = "~~~~\n[[FCC_ACTIVITY: literal]]\n~~~~\n"
        check(tilde + "[[FCC_ACTIVITY: Testando]]\nfim", tilde + "fim", listOf("Testando"))
    }
}
