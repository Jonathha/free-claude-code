package com.example.fcc

import com.example.fcc.proxy.CodexSseAnthropicRelay
import com.example.fcc.proxy.WireTranslators
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test

class CodexPublicSummaryStreamTest {
    @Test fun distinctSummaryPartsHaveDistinctBlocksWithoutSplittingDeltas() = runBlocking {
        val source = Buffer().writeUtf8("""
            data: {"type":"response.reasoning_summary_text.delta","item_id":"r1","summary_index":0,"delta":"Analisando "}
            data: {"type":"response.reasoning_summary_text.delta","item_id":"r1","summary_index":0,"delta":"entradas."}
            data: {"type":"response.reasoning_summary_text.delta","item_id":"r1","summary_index":1,"delta":"Revisando erros."}
            data: {"type":"response.reasoning_summary_text.delta","item_id":"r2","summary_index":0,"delta":"Conferindo resultado."}
            data: {"type":"response.output_text.delta","delta":"Resposta"}
        """.trimIndent())
        val events = mutableListOf<kotlinx.serialization.json.JsonObject>()
        CodexSseAnthropicRelay(source, "test") { line ->
            val payload = line.lineSequence().first { it.startsWith("data:") }.removePrefix("data:").trim()
            events.add(WireTranslators.parseObject(payload))
        }.run()
        val deltas = events.filter { it["type"]?.jsonPrimitive?.content == "content_block_delta" }
        assertEquals(listOf("0", "0", "1", "2", "3"), deltas.map { it.getValue("index").jsonPrimitive.content })
        assertEquals(listOf("Analisando ", "entradas.", "Revisando erros.", "Conferindo resultado."),
            deltas.take(4).map { it.getValue("delta").jsonObject.getValue("thinking").jsonPrimitive.content })
        assertEquals(listOf("0", "1", "2", "3"),
            events.filter { it["type"]?.jsonPrimitive?.content == "content_block_stop" }
                .map { it.getValue("index").jsonPrimitive.content })
    }
}
