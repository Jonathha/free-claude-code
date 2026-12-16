package com.example.fcc

import com.example.fcc.secrets.CredentialConversationContext
import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretRequestOutcome
import com.example.fcc.secrets.SecretSpecParser
import com.example.fcc.secrets.SecretStore
import com.example.fcc.secrets.StoredSecret
import com.example.fcc.secrets.toMeta
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretVaultPolicyTest {
    @Test
    fun invalidHostExplainsFormatWithoutChangingValidation() {
        for (entry in listOf("https://api.example.com", "*.example.com", "api.example.com:443", "api.example.com/a")) {
            val parsed = request(entry)
            assertNull(parsed.spec)
            assertTrue(parsed.error.orEmpty().contains("sem https://"))
            assertTrue(parsed.error.orEmpty().contains("hosts[0]"))
            assertTrue(parsed.error.orEmpty().contains("execute request_secret novamente"))
            assertFalse(parsed.error.orEmpty().contains(entry))
        }
        assertEquals(listOf("api.github.com"), request("api.github.com").spec?.hosts)
    }

    @Test
    fun directAddDoesNotOverwriteOrGrantMoreThanTheExactHost() {
        val store = MemoryVault()
        val broker = SecretBroker(store)
        val injector = SecretInjector(store)
        val headers = mapOf("Authorization" to "Bearer {{secret:API_KEY}}")
        assertNull(broker.addLocalCredential("API_KEY", "api.example.com", "fake-for-test"))
        assertNotNull(broker.addLocalCredential("API_KEY", "other.example.com", "fake-replacement"))
        assertNull(injector.resolveHttp("https://other.example.com/", headers, null).request)
        assertNull(injector.resolveHttp("http://api.example.com/", headers, null).request)
        assertNull(injector.resolveHttp("https://api.example.com:8443/", headers, null).request)
        assertEquals("Bearer fake-for-test",
            injector.resolveHttp("https://api.example.com/", headers, null).request?.headers?.get("Authorization"))
        assertNull(broker.addLocalCredential("LOCAL_KEY", "", "fake-local"))
        assertNull(injector.resolveHttp("https://api.example.com/", mapOf("Authorization" to "{{secret:LOCAL_KEY}}"), null).request)
    }

    @Test
    fun pendingFormResumesWithNamesOnlyAndCannotWriteTwice() = runBlocking {
        val store = MemoryVault()
        val broker = SecretBroker(store)
        val owner = CredentialConversationContext("conversation-a", "run-a")
        val pending = async(start = CoroutineStart.UNDISPATCHED) {
            broker.request(requireNotNull(request("api.example.com").spec), owner)
        }
        val req = requireNotNull(broker.pending.value)
        assertEquals("conversation-a", req.conversationId)
        assertEquals("run-a", req.runId)
        val id = req.id
        assertFalse(broker.submit("conversation-b", id, mapOf("API_KEY" to "ignored")))
        assertFalse(broker.cancel("conversation-b", id))
        assertFalse(broker.submit(owner.conversationId, "wrong-id", mapOf("API_KEY" to "ignored")))
        assertFalse(broker.submit(owner.conversationId, id, mapOf("API_KEY" to "")))
        assertEquals(id, broker.pending.value?.id)
        assertTrue(broker.submit(owner.conversationId, id, mapOf("API_KEY" to "fake-for-test")))
        assertNull(broker.pending.value)
        assertFalse(broker.submit(owner.conversationId, id, mapOf("API_KEY" to "fake-second-write")))
        assertEquals(SecretRequestOutcome.Saved(listOf("API_KEY")), pending.await())
        assertNull(broker.pending.value)
        assertEquals("fake-for-test", store.get("API_KEY")?.value)
        assertTrue(store.remove("API_KEY"))
        assertTrue(store.metas().isEmpty())
    }

    @Test
    fun aCancelledRunClearsItsFormAndCannotSubmitStaleValues() = runBlocking {
        val store = MemoryVault()
        val broker = SecretBroker(store)
        val owner = CredentialConversationContext("same-conversation", "run-1")
        val spec = requireNotNull(request("api.example.com").spec)
        val first = async(start = CoroutineStart.UNDISPATCHED) { broker.request(spec, owner) }
        val staleId = requireNotNull(broker.pending.value).id
        first.cancelAndJoin()
        assertNull(broker.pending.value)

        val laterOwner = CredentialConversationContext(owner.conversationId, "run-2")
        val second = async(start = CoroutineStart.UNDISPATCHED) { broker.request(spec, laterOwner) }
        val next = requireNotNull(broker.pending.value)
        assertEquals("run-2", next.runId)
        assertFalse(broker.submit(owner.conversationId, staleId, mapOf("API_KEY" to "stale")))
        assertNull(store.get("API_KEY"))
        assertTrue(broker.cancel(laterOwner.conversationId, next.id))
        assertEquals(SecretRequestOutcome.Cancelled, second.await())
    }

    @Test
    fun existingCredentialNeedsExplicitReplacementAtSave() = runBlocking {
        val store = MemoryVault()
        val broker = SecretBroker(store)
        val owner = CredentialConversationContext("conversation", "run")
        val spec = requireNotNull(request("api.example.com").spec)
        assertNull(broker.addLocalCredential("API_KEY", "old.example.com", "old"))

        val first = async(start = CoroutineStart.UNDISPATCHED) { broker.request(spec, owner) }
        val request = requireNotNull(broker.pending.value)
        assertFalse(broker.submit(owner.conversationId, request.id, mapOf("API_KEY" to "new")))
        assertEquals("old", store.get("API_KEY")?.value)
        assertTrue(broker.cancel(owner.conversationId, request.id))
        assertEquals(SecretRequestOutcome.Cancelled, first.await())

        val second = async(start = CoroutineStart.UNDISPATCHED) { broker.request(spec.copy(replace = true), owner) }
        val replacement = requireNotNull(broker.pending.value)
        assertTrue(broker.submit(owner.conversationId, replacement.id, mapOf("API_KEY" to "new")))
        assertEquals(SecretRequestOutcome.Saved(listOf("API_KEY")), second.await())
        assertEquals("new", store.get("API_KEY")?.value)
        assertEquals(listOf("api.example.com"), store.get("API_KEY")?.hosts)
    }

    private fun request(host: String) = SecretSpecParser.parse(Json.parseToJsonElement(
        """{"title":"Token","fields":[{"name":"API_KEY","label":"Token"}],"hosts":["$host"]}""",
    ).jsonObject)

    private class MemoryVault : SecretStore {
        private val entries = mutableMapOf<String, StoredSecret>()
        override fun get(name: String) = entries[name]
        override fun metas() = entries.values.map(StoredSecret::toMeta)
        override fun putAll(entries: List<StoredSecret>) { entries.forEach { this.entries[it.name] = it } }
        override fun remove(name: String): Boolean = entries.remove(name) != null
        override fun secretValues() = entries.values.map { it.name to it.value }
    }
}
