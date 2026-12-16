package com.example.fcc

import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.agent.DEEPSEEK_AGENT_EFFORT_GUIDE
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

    @Test fun declaredFocusBlocksFinalAcrossEveryChunkSizeUntilExplicitCompletion() {
        val input = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY_NEXT: Verificando entradas]]\n" +
            "[[FCC_ACTIVITY: Planejando]]\nNota\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\n[[FCC_FINAL]]\nRascunho prematuro"
        for (size in 1..input.length) {
            val parser = AgentPublicActivityParser()
            val visible = StringBuilder()
            input.chunked(size).forEach { parser.accept(it, { visible.append(it) }, {}) }
            parser.finish({ visible.append(it) }, {})
            assertEquals("", visible.toString())
            assertEquals(listOf("Verificando entradas"), parser.pendingPublicFoci)
            assertEquals(true, parser.needsContinuation)

            val resumed = AgentPublicActivityParser(parser.pendingPublicFoci)
            val titles = mutableListOf<String>()
            val closedPending = mutableListOf<Boolean>()
            val next = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Verificando entradas]]\n" +
                "Caso conferido\n[[FCC_ACTIVITY_UPDATE: Entradas válidas]]\n[[FCC_ACTIVITY_DONE]]\n" +
                "[[FCC_WORK_END]]\n[[FCC_FINAL]]\nResultado"
            next.chunked(size).forEach {
                resumed.accept(it, { visible.append(it) }, { titles.add(it) },
                    onDone = { closedPending.add(resumed.hasOpenPendingFocus) })
            }
            resumed.finish({ visible.append(it) }, {})
            assertEquals(listOf("Verificando entradas"), titles)
            assertEquals(listOf(false, false), closedPending)
            assertEquals(emptyList<String>(), resumed.pendingPublicFoci)
            assertEquals("Resultado", visible.toString())
            assertEquals(false, resumed.needsContinuation)
        }
    }

    @Test fun emptyPendingStageCannotCompleteAndPublicUpdateIsNotBlocked() {
        val parser = AgentPublicActivityParser(listOf("Revisão"))
        val visible = StringBuilder()
        val closedPending = mutableListOf<Boolean>()
        parser.accept("[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Revisão]]\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\n[[FCC_UPDATE]]\nProgresso", { visible.append(it) }, {},
            onDone = { closedPending.add(parser.hasOpenPendingFocus) })
        parser.finish({ visible.append(it) }, {})
        assertEquals(listOf(true, false), closedPending)
        assertEquals(listOf("Revisão"), parser.pendingPublicFoci)
        assertEquals("Progresso", visible.toString())
    }

    @Test fun nativePublicHeadingsOnlyRecognizeExplicitCompleteSections() {
        val raw = "# Entradas\nTexto. Outra frase.\n**Revisão**\nTexto\n````txt\n```\n# Literal\n````\n## Resultado"
        assertEquals(listOf("Entradas", "Revisão"), com.example.fcc.agent.nativePublicActivityHeadings(raw, false))
        assertEquals(listOf("Entradas", "Revisão", "Resultado"), com.example.fcc.agent.nativePublicActivityHeadings(raw, true))
        assertEquals(emptyList<String>(), com.example.fcc.agent.nativePublicActivityHeadings("Uma frase. Outra frase.", true))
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

    @Test fun promptExampleContainsWorkInEveryStageAndOnlyFinalTextIsVisible() {
        for (guide in listOf(AGENT_EFFORT_GUIDE, DEEPSEEK_AGENT_EFFORT_GUIDE)) {
            val lines = guide.lines()
            val begin = lines.indexOf("[[FCC_WORK_BEGIN]]")
            val end = lines.indexOf("[[FCC_WORK_END]]")
            check(begin >= 0 && end > begin)
            assertEquals(1, lines.count { it == "[[FCC_WORK_BEGIN]]" })
            assertEquals(1, lines.count { it == "[[FCC_WORK_END]]" })
            val input = lines.subList(begin, end + 1).joinToString("\n") + "\nResposta final"
            for (size in 1..input.length) {
                val parser = AgentPublicActivityParser()
                val visible = StringBuilder()
                val notes = linkedMapOf<String, StringBuilder>()
                val events = mutableListOf<String>()
                var active: String? = null
                val onText: (String) -> Unit = { visible.append(it) }
                val onActivity: (String) -> Unit = { title ->
                    check(active == null)
                    active = title
                    notes[title] = StringBuilder()
                    events += "open:$title"
                }
                val onDone: () -> Unit = {
                    active?.let { title ->
                        check(notes.getValue(title).isNotBlank())
                        events += "close:$title"
                    }
                    active = null
                }
                val onWork: (String) -> Unit = { chunk ->
                    val title = active
                    if (title == null) check(chunk.isBlank())
                    else notes.getValue(title).append(chunk)
                }
                input.chunked(size).forEach {
                    parser.accept(it, onText, onActivity, onDone = onDone, onWork = onWork)
                }
                assertEquals(false, parser.finish(onText, onActivity, onDone = onDone, onWork = onWork))
                assertEquals("Resposta final", visible.toString())
                assertEquals(listOf(
                    "open:Definindo a avaliação das expressões", "close:Definindo a avaliação das expressões",
                    "open:Conferindo o efeito do sinal na potência", "close:Conferindo o efeito do sinal na potência",
                    "open:Comparando o resultado com o previsto", "close:Comparando o resultado com o previsto",
                ), events)
                assertEquals("Para uma calculadora científica, a entrada deve respeitar a precedência matemática. O caso 2+3*4 deve resultar em 14.\n",
                    notes.getValue("Definindo a avaliação das expressões").toString())
                assertEquals("A convenção adotada exige que -2^2 resulte em -4 e (-2)^2 em 4. A ordem de avaliação precisa distinguir esses casos.\n",
                    notes.getValue("Conferindo o efeito do sinal na potência").toString())
                assertEquals("Neste exemplo, se a conferência devolver 4 para -2^2, há uma divergência com o resultado esperado de -4. É necessário revisar a precedência do sinal e repetir os casos antes de entregar.\n",
                    notes.getValue("Comparando o resultado com o previsto").toString())
            }
        }
    }

    @Test fun unmarkedDeepSeekProgressAfterWorkKeepsTheContinuationIndicatorUntilFinal() {
        val parser = AgentPublicActivityParser()
        val phases = mutableListOf<Boolean>()
        val visible = StringBuilder()
        val onText: (String) -> Unit = {
            if (it.isNotBlank()) phases += parser.isIntermediateText(deepSeek = true)
            visible.append(it)
        }
        val input = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Planejando]]\nNota\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\nVou conferir.\n[[FCC_FINAL]]\nConcluído."
        input.chunked(3).forEach { parser.accept(it, onText, {}) }
        assertEquals(true, phases.first())
        assertEquals(false, phases.last())
        assertEquals(true, parser.hasExplicitFinal)
        assertEquals(false, parser.isIntermediateText(deepSeek = true))
        assertEquals("Vou conferir.\nConcluído.", visible.toString())
        assertEquals(false, parser.needsContinuation)
        val direct = AgentPublicActivityParser()
        direct.accept("Resposta direta", {}, {})
        assertEquals(false, direct.isIntermediateText(deepSeek = true))
        val legacy = AgentPublicActivityParser()
        legacy.accept("[[FCC_ACTIVITY: Conferindo]]\nVou continuar.", {}, {})
        assertEquals(true, legacy.isIntermediateText(deepSeek = true))
        assertEquals(false, legacy.isIntermediateText(deepSeek = false))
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
