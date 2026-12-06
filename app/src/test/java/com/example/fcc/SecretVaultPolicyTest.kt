package com.example.fcc

import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretRequestOutcome
import com.example.fcc.secrets.SecretSpecParser
import com.example.fcc.secrets.SecretStore
import com.example.fcc.secrets.StoredSecret
import com.example.fcc.secrets.toMeta
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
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
        val pending = async(start = CoroutineStart.UNDISPATCHED) { broker.request(requireNotNull(request("api.example.com").spec)) }
        val id = requireNotNull(broker.pending.value).id
        assertFalse(broker.submit("wrong-id", mapOf("API_KEY" to "ignored")))
        assertFalse(broker.submit(id, mapOf("API_KEY" to "")))
        assertEquals(id, broker.pending.value?.id)
        assertTrue(broker.submit(id, mapOf("API_KEY" to "fake-for-test")))
        assertNull(broker.pending.value)
        assertFalse(broker.submit(id, mapOf("API_KEY" to "fake-second-write")))
        assertEquals(SecretRequestOutcome.Saved(listOf("API_KEY")), pending.await())
        assertNull(broker.pending.value)
        assertEquals("fake-for-test", store.get("API_KEY")?.value)
        assertTrue(store.remove("API_KEY"))
        assertTrue(store.metas().isEmpty())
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
