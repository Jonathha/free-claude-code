package com.example.fcc

import com.example.fcc.agent.*
import com.example.fcc.auth.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class DeepSeekCompactionGenerationTest {
    private val system = "[IDENTIDADE E FLUXO DO AGENTE]\n[FCC_SESSION_SCOPE:11111111-1111-1111-1111-111111111111]"
    private fun request(messages: List<JsonObject>) = buildJsonObject {
        put("system", system)
        put("messages", JsonArray(messages))
    }

    @Test fun compactedGenerationDoesNotReuseOriginalChat() {
        val old = request(listOf(agentUserMessage("pedido")))
        val oldKey = deepSeekWebSystemKey(old)
        val oldTurns = deepSeekWebTurns(old)
        val sessions = DeepSeekWebChatSessions()
        sessions.put(DeepSeekWebFingerprint.chain(oldKey, oldTurns).last(),
            DeepSeekWebChatSessions.Entry("old", "m", "account"))
        val memory = compactedMemoryMessage("memória")
        val compact = request(listOf(memory, agentUserMessage("pedido")))
        val newKey = deepSeekWebSystemKey(compact)
        val newTurns = deepSeekWebTurns(compact)
        assertNotEquals(oldKey, newKey)
        assertNull(sessions.find(DeepSeekWebFingerprint.chain(newKey, newTurns), newTurns, "m", "account"))
        assertEquals(newKey, deepSeekWebSystemKey(request(listOf(memory, agentUserMessage("outro turno")))))
        assertNotEquals(newKey, deepSeekWebSystemKey(request(listOf(compactedMemoryMessage("memória")))))
        assertEquals(1, sessions.size())
    }

    @Test fun readOnlySessionCannotEmitTerminalCommand() {
        val read = LocalToolRegistry.buildAnthropicToolsSchema().filterIsInstance<JsonObject>()
            .first { it["name"]?.jsonPrimitive?.content == "read_file" }
        val payload = JsonObject(request(listOf(agentUserMessage("ler"))) + ("tools" to JsonArray(listOf(read))))
        val terminal = requireNotNull(DeepSeekWebTerminal.forRequest(payload, "test"))
        assertNull(terminal.parseCall("<fcc-terminal:test>{\"command\":\"pwd\"}</fcc-terminal>"))
        assertEquals("read_file", terminal.parseCall(
            "<fcc-terminal:test>{\"tool\":\"read_file\",\"arguments\":{\"path\":\"a.txt\"}}</fcc-terminal>")?.name)
    }
}
