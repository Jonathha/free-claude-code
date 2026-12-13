package com.example.fcc.integrity

import org.junit.Assert.*
import org.junit.Test

class PresenceHandshakeTest {
    @Test fun challengeRechecksChainBeforeSigningAndRetriesOnlyOnce() {
        for (reply in listOf(200, 403, 428, 503)) {
            val events = mutableListOf<String>()
            val result = presenceHandshake(recheckKey = { events.add("check") }) { attest ->
                events.add(if (attest) "signed chain" else "heartbeat")
                if (attest) reply else 428
            }
            assertEquals(reply, result)
            assertEquals(listOf("heartbeat", "check", "signed chain"), events)
        }
    }

    @Test fun otherResponsesNeverSendChainOrRegenerateKey() {
        for (reply in listOf(200, 403, 409, 423, 429, 451, 503)) {
            val result = presenceHandshake(recheckKey = { fail("Unexpected renewal") }) { attest ->
                assertFalse(attest)
                reply
            }
            assertEquals(reply, result)
        }
    }

    @Test fun renewalRequiresMissingExpiredOrMismatchedKey() {
        assertFalse(needsPresenceKey(true, 101L, 100L))
        assertTrue(needsPresenceKey(true, 100L, 100L))
        assertTrue(needsPresenceKey(true, 99L, 100L))
        assertTrue(needsPresenceKey(true, null, 100L))
        assertTrue(needsPresenceKey(false, 101L, 100L))
    }

    @Test fun failedRenewalStopsBeforeAttestedRequest() {
        var sends = 0
        assertThrows(IllegalStateException::class.java) {
            presenceHandshake(recheckKey = { error("Keystore unavailable") }) {
                sends++
                428
            }
        }
        assertEquals(1, sends)
    }
}
