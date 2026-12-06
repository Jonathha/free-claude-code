package com.example.fcc

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT
import com.example.fcc.agent.ParsedToolCall
import com.example.fcc.agent.appendDeepSeekToolFormatRepair
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.agent.isDeepSeekToolFormatRepair
import com.example.fcc.agent.toolRepairSignature
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekToolFormatRepairTest {
    @Test fun repairAddsOneExplicitTurnAndOnlyMarksThatRequest() {
        val turns = mutableListOf<JsonObject>()
        appendDeepSeekToolFormatRepair(turns)
        assertEquals("user", turns.single()["role"]?.jsonPrimitive?.content)
        assertEquals(DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT, turns.single()["content"]?.jsonPrimitive?.content)
        val tools = JsonArray(emptyList())
        assertFalse(isDeepSeekToolFormatRepair(buildAgentRequestPayload("model", "system", tools, turns)))
        assertTrue(isDeepSeekToolFormatRepair(buildAgentRequestPayload(
            "model", "system", tools, turns, deepSeekToolFormatRepair = true,
        )))
    }

    @Test fun changingDescriptionDoesNotPermitRepeatingTerminalCommand() {
        fun call(command: String, description: String) = ParsedToolCall(
            id = description, name = "run_terminal_command",
            input = buildJsonObject { put("command", command); put("description", description) },
            stepId = description,
        )
        assertEquals(call("pwd", "Antes").toolRepairSignature(), call("pwd", "Depois").toolRepairSignature())
        assertNotEquals(call("pwd", "Antes").toolRepairSignature(), call("ls", "Depois").toolRepairSignature())
    }
}
