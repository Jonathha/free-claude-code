package com.example.fcc

import com.example.fcc.secrets.CredentialOperationGate
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CredentialOperationGateTest {
    @Test fun approvalIsBoundToOneInvocationAndItsOwningConversation() = runTest {
        val gate = CredentialOperationGate()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            gate.authorize("chat-a", "POST", "https://api.example.org/items?hidden=value", setOf("EXAMPLE_TOKEN"))
        }
        val firstPrompt = gate.pending.value.single()
        assertEquals("POST", firstPrompt.method)
        assertEquals("https://api.example.org", firstPrompt.destination)
        assertEquals(listOf("EXAMPLE_TOKEN"), firstPrompt.credentialNames)
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            gate.authorize("chat-a", "POST", "https://api.example.org/other", setOf("EXAMPLE_TOKEN"))
        }
        val secondPrompt = gate.pending.value.last()
        assertNotEquals(firstPrompt.id, secondPrompt.id)
        assertFalse(gate.resolve("chat-b", firstPrompt.id, true))
        assertFalse(first.isCompleted)
        assertTrue(gate.resolve("chat-a", firstPrompt.id, true))
        assertTrue(first.await())
        assertFalse(gate.resolve("chat-a", firstPrompt.id, true))
        assertFalse(second.isCompleted)
        assertTrue(gate.resolve("chat-a", secondPrompt.id, false))
        assertFalse(second.await())
        assertTrue(gate.pending.value.isEmpty())
    }

    @Test fun listingIsExplicitAndCancellationRemovesItsTicket() = runTest {
        val gate = CredentialOperationGate()
        val request = async(start = CoroutineStart.UNDISPATCHED) { gate.authorizeListing("chat-b") }
        val prompt = gate.pending.value.single()
        assertNull(prompt.method)
        assertNull(prompt.destination)
        assertTrue(prompt.credentialNames.isEmpty())
        request.cancelAndJoin()
        assertTrue(gate.pending.value.isEmpty())
        assertFalse(gate.resolve("chat-b", prompt.id, true))
        val next = async(start = CoroutineStart.UNDISPATCHED) { gate.authorizeListing("chat-b") }
        assertTrue(gate.resolve("chat-b", gate.pending.value.single().id, true))
        assertTrue(next.await())
    }

    @Test fun unacceptableDestinationsDoNotOpenAnApproval() = runTest {
        val gate = CredentialOperationGate()
        for (url in listOf("http://api.example.org", "https://user@api.example.org", "https://api.example.org:8443", "https://api.example.org/#x")) {
            assertFalse(gate.authorize("chat-a", "GET", url, setOf("EXAMPLE_TOKEN")))
        }
        assertFalse(gate.authorize("chat-a", "GET", "https://api.example.org", emptySet()))
        assertTrue(gate.pending.value.isEmpty())
    }
}
