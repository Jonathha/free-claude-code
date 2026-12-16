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

    @Test fun canonicalReportPayloadHashMatchesLengthPrefixedUtf8Format() {
        val base = ProblemReportPayload(
            manufacturer = "Google",
            model = "Pixel 8",
            androidVersion = "15",
            androidSdk = 35,
            appVersion = "1.0.0",
            message = "Falha café",
            errorLogs = "L1\nL2",
            screenLogs = "",
            requestId = "11111111-1111-4111-8111-111111111111",
        )
        val expectedCanonical = "6:Google\n7:Pixel 8\n2:15\n2:35\n5:1.0.0\n11:Falha café\n5:L1\nL2\n0:"
        val expectedHash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(expectedCanonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { b ->
                val n = b.toInt() and 255
                "${"0123456789abcdef"[n ushr 4]}${"0123456789abcdef"[n and 15]}"
            }
        assertEquals(expectedHash, canonicalReportPayloadHash(base))
        assertEquals(expectedHash, canonicalReportPayloadHash(base.copy(requestId = "22222222-2222-4222-8222-222222222222")))
    }
}
