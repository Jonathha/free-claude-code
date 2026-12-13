package com.example.fcc.integrity

import org.junit.Assert.*
import org.junit.Test

class ApkIdentityTest {
    @Test fun candidateMustMatchOfferPackageVersionAndOfficialSigner() {
        val signer = ReleasePresence.OFFICIAL_SIGNER
        val installed = ApkIdentity("app", 5, "OB5", setOf(signer))
        val next = installed.copy(code = 6, name = "OB6")
        fun accepts(candidate: ApkIdentity) = candidate.matchesUpdate(installed, 6, "OB6", signer)
        assertTrue(accepts(next))
        assertFalse(accepts(next.copy(pkg = "other")))
        assertFalse(accepts(next.copy(code = 7)))
        assertFalse(accepts(next.copy(name = "other")))
        assertFalse(accepts(next.copy(signers = setOf("other"))))
        assertFalse(next.matchesUpdate(next, 6, "OB6", signer))
        assertFalse(next.matchesUpdate(installed, 6, "OB6", null))
        assertFalse(next.matchesUpdate(installed.copy(signers = setOf("other")), 6, "OB6", signer))
    }
}
