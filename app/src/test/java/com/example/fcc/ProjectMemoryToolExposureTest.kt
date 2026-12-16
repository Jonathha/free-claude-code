package com.example.fcc

import com.example.fcc.agent.memoryToolSchemas
import com.example.fcc.agent.withoutProjectMemoryTools
import com.example.fcc.auth.deepSeekAdditionalSchemas
import com.example.fcc.auth.parseDeepSeekAdditionalCall
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ProjectMemoryToolExposureTest {
    @Test fun emptyWorkspaceOnlyAdvertisesSaveAndRelayRejectsSearch() {
        val schemas = deepSeekAdditionalSchemas(JsonArray(memoryToolSchemas(false)))
        assertEquals(listOf("save_memory"), schemas.map { it.getValue("name").jsonPrimitive.content })
        val frame = Json.parseToJsonElement("""{"tool":"search_memory","arguments":{"query":"compilação"}}""").jsonObject
        assertNull(parseDeepSeekAdditionalCall(frame, schemas))
    }

    @Test fun availableNotesEnableLookupButScopeIsNeverAModelArgument() {
        val schemas = deepSeekAdditionalSchemas(JsonArray(memoryToolSchemas(true)))
        assertEquals(setOf("save_memory", "search_memory", "update_memory"),
            schemas.map { it.getValue("name").jsonPrimitive.content }.toSet())
        val frame = Json.parseToJsonElement("""{"tool":"search_memory","arguments":{"query":"compilação"}}""").jsonObject
        assertNotNull(parseDeepSeekAdditionalCall(frame, schemas))
        val foreign = JsonObject(frame + ("arguments" to JsonObject(frame.getValue("arguments").jsonObject +
            ("scope" to JsonPrimitive("wrong-workspace")))))
        assertNull(parseDeepSeekAdditionalCall(foreign, schemas))
    }

    @Test fun checkpointDropsOnlyMemoryCallsAndTheirPairedResults() {
        val messages = Json.parseToJsonElement("""
            [
              {"role":"assistant","content":[
                {"type":"text","text":"investigando"},
                {"type":"tool_use","id":"mem","name":"search_memory","input":{"query":"consulta privada"}},
                {"type":"tool_use","id":"file","name":"read_file","input":{"path":"app.kt"}}]},
              {"role":"user","content":[
                {"type":"tool_result","tool_use_id":"mem","content":"nota privada"},
                {"type":"tool_result","tool_use_id":"file","content":"conteúdo do arquivo"}]},
              {"role":"assistant","content":[{"type":"tool_use","id":"save","name":"save_memory","input":{}}]},
              {"role":"user","content":[{"type":"tool_result","tool_use_id":"save","content":"salvo"}]}
            ]
        """.trimIndent()).jsonArray.map { it.jsonObject }
        val durable = withoutProjectMemoryTools(messages)
        assertEquals(2, durable.size)
        assertFalse(durable.toString().contains("privada"))
        assertFalse(durable.toString().contains("save_memory"))
        assertTrue(durable.toString().contains("investigando"))
        assertTrue(durable.toString().contains("conteúdo do arquivo"))
        assertTrue(durable.toString().contains("read_file"))
    }
}
