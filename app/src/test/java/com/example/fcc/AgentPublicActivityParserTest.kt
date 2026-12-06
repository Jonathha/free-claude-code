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

    @Test fun ordinaryMarkdownAndMalformedActivityArePreserved() {
        val ordinary = "Texto [com colchetes]\n[link](https://x.com)\n[[FCC_ACTIVITY: inválido\nResposta"
        check(ordinary, ordinary, emptyList())
        val oversized = "[[FCC_ACTIVITY: " + "x".repeat(300) + "]]\nfim"
        check(oversized, oversized, emptyList())
    }

    @Test fun fencedCodeIsNotAnActivity() {
        val fence = "```"
        val code = "${fence}txt\n[[FCC_ACTIVITY: literal]]\n$fence\n"
        check(code + "[[FCC_ACTIVITY: Validando]]\nfim", code + "fim", listOf("Validando"))
        val tilde = "~~~~\n[[FCC_ACTIVITY: literal]]\n~~~~\n"
        check(tilde + "[[FCC_ACTIVITY: Testando]]\nfim", tilde + "fim", listOf("Testando"))
    }
}
